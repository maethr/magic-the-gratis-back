package com.alolorsus.collector.scryfall;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alolorsus.collector.dao.CacheScryfallDao;
import com.alolorsus.collector.entity.CacheScryfall;

/**
 * Intermediario con Scryfall: la web pide las búsquedas y las cartas a este servidor, que las guarda.
 * <ul>
 * <li>Respeta las normas de Scryfall: User-Agent propio y como mucho unas 8 peticiones por segundo.</li>
 * <li>Si Scryfall pide esperar (429), espera lo que diga y lo reintenta.</li>
 * <li>Si Scryfall falla y hay una copia aunque esté caducada, sirve esa copia: mejor algo que un hueco.</li>
 * <li>Cada madrugada refresca lo que se ha usado en los últimos días (la portada incluida) y olvida lo que nadie pide.</li>
 * </ul>
 * Solo admite rutas de lectura de la API pública y siempre contra api.scryfall.com.
 */
@Component
public class ScryfallIntermediario {

	public record Respuesta(int estado, String cuerpo, String origen) { }

	private static final Logger log = LoggerFactory.getLogger(ScryfallIntermediario.class);
	private static final String API = "https://api.scryfall.com/";
	public static final Pattern RUTAS_GET = Pattern.compile(
			"^(cards/(search|autocomplete|named|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(/rulings)?)|sets(/[a-z0-9]{2,8})?|catalog/[a-z-]{3,40}|symbology)$");
	public static final String RUTA_POST = "cards/collection";
	private static final long PAUSA_MS = 125;
	private static final int MAX_RESPUESTA = 6 * 1024 * 1024;

	private final CacheScryfallDao cache;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
			.followRedirects(HttpClient.Redirect.NORMAL).build();
	private long siguienteHueco = 0;

	public ScryfallIntermediario(CacheScryfallDao cache) {
		this.cache = cache;
	}

	public Respuesta get(String ruta, String consulta) {
		return pedir(ruta + (consulta == null || consulta.isBlank() ? "" : "?" + consulta), null);
	}

	public Respuesta post(String ruta, String cuerpo) {
		return pedir(ruta, cuerpo);
	}

	private Respuesta pedir(String ruta, String cuerpo) {
		String clave = resumen((cuerpo == null ? "GET " : "POST ") + ruta + "\n" + (cuerpo == null ? "" : cuerpo));
		Instant ahora = Instant.now();
		Optional<CacheScryfall> guardada = cache.findById(clave);
		if (guardada.isPresent() && guardada.get().getCaduca().isAfter(ahora)) {
			cache.marcarUso(clave, ahora);
			return new Respuesta(guardada.get().getEstado(), guardada.get().getRespuesta(), "HIT");
		}
		try {
			Respuesta nueva = llamar(ruta, cuerpo);
			if (guardable(nueva)) {
				CacheScryfall c = guardada.orElseGet(CacheScryfall::new);
				c.setClave(clave); c.setRuta(ruta); c.setCuerpoPeticion(cuerpo);
				c.setEstado(nueva.estado()); c.setRespuesta(nueva.cuerpo());
				c.setCaduca(ahora.plus(vida(ruta))); c.setUsada(ahora);
				cache.save(c);
				return nueva;
			}
			if (guardada.isPresent()) return viejo(guardada.get(), clave, ahora);
			return nueva;
		} catch (IOException e) {
			if (guardada.isPresent()) return viejo(guardada.get(), clave, ahora);
			return new Respuesta(502, "{\"object\":\"error\",\"details\":\"Scryfall no responde\"}", "ERROR");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new Respuesta(503, "{\"object\":\"error\",\"details\":\"Interrumpido\"}", "ERROR");
		}
	}

	private Respuesta viejo(CacheScryfall c, String clave, Instant ahora) {
		cache.marcarUso(clave, ahora);
		return new Respuesta(c.getEstado(), c.getRespuesta(), "STALE");
	}

	private static boolean guardable(Respuesta r) {
		return (r.estado() == 200 || r.estado() == 404) && r.cuerpo() != null && r.cuerpo().length() <= MAX_RESPUESTA;
	}

	/** Las cartas por id, las ediciones y los catálogos cambian poco: una semana. Lo demás, un día. */
	private static Duration vida(String ruta) {
		boolean estable = ruta.startsWith("sets") || ruta.startsWith("catalog/") || ruta.startsWith("symbology")
				|| (ruta.startsWith("cards/") && !ruta.startsWith("cards/search") && !ruta.startsWith("cards/autocomplete")
						&& !ruta.startsWith("cards/named") && !ruta.startsWith(RUTA_POST));
		return estable ? Duration.ofDays(7) : Duration.ofHours(26);
	}

	/** Una petición a Scryfall, dejando su hueco entre peticiones y esperando si pide calma (429). */
	private Respuesta llamar(String ruta, String cuerpo) throws IOException, InterruptedException {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(API + ruta)).timeout(Duration.ofSeconds(20))
				.header("User-Agent", "MagicTheGratis/1.0").header("Accept", "application/json");
		HttpRequest req = cuerpo == null ? b.GET().build()
				: b.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build();
		HttpResponse<String> r = null;
		for (int intento = 0; intento < 3; intento++) {
			esperarTurno();
			r = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if (r.statusCode() != 429) break;
			long espera = r.headers().firstValue("Retry-After").map(v -> { try { return Long.parseLong(v.trim()) * 1000; } catch (NumberFormatException e) { return 1000L; } }).orElse(1000L * (intento + 1));
			Thread.sleep(Math.min(espera, 5000));
		}
		return new Respuesta(r.statusCode(), r.body(), "MISS");
	}

	private void esperarTurno() throws InterruptedException {
		long espera;
		synchronized (this) {
			long ahora = System.currentTimeMillis();
			long hueco = Math.max(ahora, siguienteHueco);
			siguienteHueco = hueco + PAUSA_MS;
			espera = hueco - ahora;
		}
		if (espera > 0) Thread.sleep(espera);
	}

	/** De madrugada: refresca lo usado en los últimos 3 días que caduca hoy y olvida lo que nadie pide desde hace 3 semanas. */
	@Scheduled(cron = "0 30 4 * * *")
	public void refrescarDeMadrugada() {
		Instant ahora = Instant.now();
		List<CacheScryfall> lista = cache.porRefrescar(ahora.minus(Duration.ofDays(3)), ahora.plus(Duration.ofHours(30)), PageRequest.of(0, 600));
		int hechas = 0;
		for (CacheScryfall c : lista) {
			try {
				Respuesta r = llamar(c.getRuta(), c.getCuerpoPeticion());
				if (guardable(r)) {
					c.setEstado(r.estado()); c.setRespuesta(r.cuerpo()); c.setCaduca(Instant.now().plus(vida(c.getRuta())));
					cache.save(c); hechas++;
				}
			} catch (IOException e) {
				log.warn("No se pudo refrescar {}: {}", c.getRuta(), e.getMessage());
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
		}
		int olvidadas = cache.olvidarSinUso(ahora.minus(Duration.ofDays(21)));
		log.info("Caché de Scryfall: {} refrescadas, {} olvidadas", hechas, olvidadas);
	}

	private static String resumen(String texto) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
