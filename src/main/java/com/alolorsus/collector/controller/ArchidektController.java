package com.alolorsus.collector.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.RequestEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Mazos públicos de Archidekt para la sección «Mazos populares» de Explorar.
 * Se piden desde aquí (no desde el navegador) para guardarlos un día en memoria y no
 * cargar a Archidekt con una petición por visitante. Solo se devuelve lo que la web usa.
 */
@RestController
@RequestMapping("/collector/publico/archidekt")
@SuppressWarnings({ "rawtypes", "unchecked" })
public class ArchidektController {

	private static final String API = "https://archidekt.com/api/decks/";
	private static final long UN_DIA = 24L * 60 * 60 * 1000;
	private static final int MAX_CACHE = 400;
	/** Formatos de Archidekt que la web sabe validar. */
	private static final Set<Integer> FORMATOS = Set.of(1, 2, 3, 4, 5, 6, 13, 15);
	private static final Set<String> ORDENES = Set.of("-viewCount", "-updatedAt", "-createdAt");

	private final RestTemplate http = new RestTemplate();
	private final HttpHeaders cabeceras = new HttpHeaders();
	private final Map<String, Object[]> cache = new ConcurrentHashMap<>();

	public ArchidektController() {
		cabeceras.set(HttpHeaders.USER_AGENT, "MagicTheGratis/1.0 (colecciones y proxies)");
		cabeceras.set(HttpHeaders.ACCEPT, "application/json");
	}

	@GetMapping("/mazos")
	public Map<String, Object> mazos(@RequestParam(defaultValue = "3") int formato,
			@RequestParam(defaultValue = "-viewCount") String orden,
			@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "1") int pagina) {
		if (!FORMATOS.contains(formato) || !ORDENES.contains(orden) || pagina < 1 || pagina > 15 || q.length() > 60) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		String url = API + "v3/?deckFormat=" + formato + "&orderBy=" + orden + "&page=" + pagina
				+ (q.isBlank() ? "" : "&name=" + URLEncoder.encode(q.trim(), StandardCharsets.UTF_8));
		return guardado(url, () -> mazosDe(url));
	}

	private Map<String, Object> mazosDe(String url) {
		{
			Map r = pedir(url);
			List<Map<String, Object>> lista = new ArrayList<>();
			for (Object o : (List) r.getOrDefault("results", List.of())) {
				Map d = (Map) o;
				if (Boolean.TRUE.equals(d.get("private")) || Boolean.TRUE.equals(d.get("unlisted"))) continue;
				Map<String, Object> m = new LinkedHashMap<>();
				m.put("id", d.get("id"));
				m.put("nombre", d.get("name"));
				m.put("cartas", d.get("size"));
				m.put("formato", d.get("deckFormat"));
				m.put("imagen", d.get("featured"));
				m.put("vistas", d.get("viewCount"));
				m.put("actualizado", d.get("updatedAt"));
				m.put("colores", d.get("colors"));
				m.put("autor", d.get("owner") instanceof Map own ? own.get("username") : null);
				List<String> etiquetas = new ArrayList<>();
				if (d.get("tags") instanceof List ts) for (Object t : ts) if (t instanceof Map tm && etiquetas.size() < 3) etiquetas.add(String.valueOf(tm.get("name")));
				m.put("etiquetas", etiquetas);
				lista.add(m);
			}
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("total", r.get("count"));
			out.put("hayMas", r.get("next") != null);
			out.put("mazos", lista);
			return out;
		}
	}

	@GetMapping("/mazos/{id}")
	public Map<String, Object> mazo(@PathVariable long id) {
		String url = API + id + "/";
		return guardado(url, () -> {
			Map d = pedir(url);
			if (Boolean.TRUE.equals(d.get("private"))) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
			// Categorías que Archidekt deja fuera del mazo (Maybeboard y las que el autor marca así)
			Set<String> fuera = new java.util.HashSet<>(Set.of("Maybeboard"));
			if (d.get("categories") instanceof List cs) for (Object c : cs) {
				Map cm = (Map) c;
				if (Boolean.FALSE.equals(cm.get("includedInDeck"))) fuera.add(String.valueOf(cm.get("name")));
			}
			List<Map<String, Object>> cartas = new ArrayList<>();
			for (Object o : (List) d.getOrDefault("cards", List.of())) {
				Map c = (Map) o;
				List<String> cats = c.get("categories") instanceof List l ? (List<String>) l : List.of();
				if (!cats.isEmpty() && fuera.contains(cats.get(0))) continue;
				Map card = (Map) c.get("card");
				if (card == null || card.get("uid") == null) continue;
				Map oracle = (Map) card.getOrDefault("oracleCard", Map.of());
				Map ed = (Map) card.getOrDefault("edition", Map.of());
				Map<String, Object> m = new LinkedHashMap<>();
				m.put("scryfallId", card.get("uid"));
				m.put("oracleId", oracle.get("uid"));
				m.put("nombre", oracle.get("name"));
				m.put("cantidad", c.get("quantity"));
				m.put("categoria", cats.isEmpty() ? null : cats.get(0));
				m.put("zona", cats.contains("Commander") ? "comandante" : cats.contains("Sideboard") ? "banquillo" : "principal");
				m.put("foil", "Foil".equals(c.get("modifier")));
				m.put("edicion", ed.get("editioncode"));
				m.put("numero", card.get("collectorNumber"));
				m.put("coste", oracle.get("cmc"));
				m.put("tipos", oracle.get("types"));
				cartas.add(m);
			}
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("id", d.get("id"));
			out.put("nombre", d.get("name"));
			out.put("formato", d.get("deckFormat"));
			out.put("imagen", d.get("featured"));
			out.put("vistas", d.get("viewCount"));
			out.put("actualizado", d.get("updatedAt"));
			out.put("autor", d.get("owner") instanceof Map own ? own.get("username") : null);
			out.put("descripcion", textoDe(d.get("description")));
			out.put("enlace", "https://archidekt.com/decks/" + d.get("id"));
			out.put("cartas", cartas);
			return out;
		});
	}

	/** Cuántos mazos de un comandante se leen para calcular sus cartas más jugadas. */
	private static final int MAZOS_MUESTRA = 12;

	/**
	 * Un comandante visto por la comunidad: sus mazos públicos más vistos en Archidekt y las cartas
	 * que más se repiten en ellos (cálculo propio sobre esa muestra). Se guarda un día.
	 */
	@GetMapping("/comandante")
	public Map<String, Object> comandante(@RequestParam String nombre) {
		String n = nombre.trim();
		if (n.length() < 2 || n.length() > 141 || !n.matches("[\\p{L}\\p{N} ,'\\-.!?&:/]+")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		String url = API + "v3/?deckFormat=3&orderBy=-viewCount&commanderName=" + URLEncoder.encode(n, StandardCharsets.UTF_8);
		return guardado("comandante2|" + n.toLowerCase(), () -> {
			Map<String, Object> lista = mazosDe(url);
			List<Map<String, Object>> mazos = (List<Map<String, Object>>) lista.get("mazos");
			Map<String, Map<String, Object>> cuenta = new LinkedHashMap<>();
			int leidos = 0;
			List<Object> leidosIds = new ArrayList<>();
			for (Map<String, Object> m : mazos) {
				if (leidos >= MAZOS_MUESTRA) break;
				Map<String, Object> d;
				try { d = mazo(((Number) m.get("id")).longValue()); } catch (RuntimeException e) { continue; }
				leidos++;
				leidosIds.add(m.get("id"));
				Set<String> vistas = new java.util.HashSet<>();
				for (Map<String, Object> c : (List<Map<String, Object>>) d.get("cartas")) {
					String oracle = String.valueOf(c.get("oracleId"));
					List<?> tipos = c.get("tipos") instanceof List<?> t ? t : List.of();
					if (!"principal".equals(c.get("zona")) || tipos.contains("Land") && String.valueOf(c.get("nombre")).matches("(Snow-Covered )?(Plains|Island|Swamp|Mountain|Forest|Wastes)")) continue;
					if (!vistas.add(oracle)) continue;
					Map<String, Object> e = cuenta.computeIfAbsent(oracle, k -> {
						Map<String, Object> x = new LinkedHashMap<>();
						x.put("oracleId", oracle); x.put("scryfallId", c.get("scryfallId")); x.put("nombre", c.get("nombre"));
						x.put("tipos", tipos); x.put("mazos", 0); x.put("en", new ArrayList<>());
						return x;
					});
					e.put("mazos", (Integer) e.get("mazos") + 1);
					((List<Object>) e.get("en")).add(m.get("id"));
				}
			}
			final int total = leidos;
			List<Map<String, Object>> cartas = cuenta.values().stream()
					// Las que llevan al menos 2 mazos: así se puede filtrar por estilo (etiquetas) en el navegador
					.filter(e -> total > 0 && (Integer) e.get("mazos") >= Math.min(2, total))
					.sorted((a, b) -> (Integer) b.get("mazos") - (Integer) a.get("mazos"))
					.limit(180).toList();
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("comandante", n);
			out.put("muestra", total);
			out.put("totalMazos", lista.get("total"));
			out.put("mazos", mazos.subList(0, Math.min(12, mazos.size())));
			out.put("leidos", leidosIds);
			out.put("cartas", cartas);
			return out;
		});
	}

	/** La descripción viene en formato Quill ({ops:[{insert:"…"}]}) o como texto: se deja en texto plano y corto. */
	private static String textoDe(Object desc) {
		if (desc == null) return null;
		String s = String.valueOf(desc);
		StringBuilder t = new StringBuilder();
		if (s.startsWith("{")) {
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"insert\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(s);
			while (m.find() && t.length() < 700) t.append(m.group(1).replace("\\n", "\n").replace("\\\"", "\""));
		} else {
			t.append(s);
		}
		String r = t.toString().trim();
		return r.isEmpty() ? null : (r.length() > 700 ? r.substring(0, 700) + "…" : r);
	}

	private Map pedir(String url) {
		try {
			Map r = http.exchange(RequestEntity.get(java.net.URI.create(url)).headers(cabeceras).build(), Map.class).getBody();
			if (r == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
			return r;
		} catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		} catch (RestClientException e) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Archidekt no responde");
		}
	}

	private <T> T guardado(String clave, Supplier<T> pedir) {
		Object[] g = cache.get(clave);
		long ahora = System.currentTimeMillis();
		if (g != null && ahora - (long) g[0] < UN_DIA) return (T) g[1];
		T v = pedir.get();
		if (cache.size() >= MAX_CACHE) cache.entrySet().removeIf(e -> ahora - (long) e.getValue()[0] >= UN_DIA);
		if (cache.size() >= MAX_CACHE) cache.clear();
		cache.put(clave, new Object[] { ahora, v });
		return v;
	}
}
