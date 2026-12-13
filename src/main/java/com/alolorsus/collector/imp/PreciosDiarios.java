package com.alolorsus.collector.imp;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import com.alolorsus.collector.dao.PrecioDiaDao;
import com.alolorsus.collector.entity.PrecioDia;
import com.alolorsus.collector.seguridad.Ids;

/**
 * Cada mañana guarda el precio de hoy de todas las impresiones que alguien tiene guardadas.
 * Pide a Scryfall de 75 en 75 con una pausa entre peticiones, como piden sus normas.
 */
@Component
@EnableScheduling
@SuppressWarnings({ "rawtypes", "unchecked" })
public class PreciosDiarios {

	private static final Logger log = LoggerFactory.getLogger(PreciosDiarios.class);
	private static final String API = "https://api.scryfall.com/cards/collection";
	private static final int MAX_POR_DIA = 30000;

	private final PrecioDiaDao precios;
	private final RestTemplate http = new RestTemplate();
	private final AtomicBoolean enMarcha = new AtomicBoolean(false);

	public PreciosDiarios(PrecioDiaDao precios) {
		this.precios = precios;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void alArrancar() {
		new Thread(this::recoger, "precios-diarios").start();
	}

	@Scheduled(cron = "0 15 7 * * *")
	public void cadaManana() {
		recoger();
	}

	/** Recoge lo que falte de hoy: si se corta a medias, la siguiente vez sigue donde se quedó. */
	public void recoger() {
		if (!enMarcha.compareAndSet(false, true)) return;
		try {
			LocalDate hoy = LocalDate.now();
			Set<String> hechos = new HashSet<>(precios.idsDelDia(hoy));
			// Tope por ejecución para no abusar de Scryfall aunque alguien guarde miles de ids
			List<String> faltan = precios.idsGuardados().stream().filter(id -> Ids.esUuid(id) && !hechos.contains(id)).limit(MAX_POR_DIA).toList();
			if (faltan.isEmpty()) return;
			HttpHeaders h = new HttpHeaders();
			h.set(HttpHeaders.USER_AGENT, "MagicTheGratis/1.0 (precios diarios)");
			h.setAccept(List.of(MediaType.APPLICATION_JSON));
			h.setContentType(MediaType.APPLICATION_JSON);
			int guardados = 0;
			for (int i = 0; i < faltan.size(); i += 75) {
				guardados += lote(faltan.subList(i, Math.min(i + 75, faltan.size())), hoy, h);
			}
			log.info("Precios de {}: {} impresiones guardadas", hoy, guardados);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			enMarcha.set(false);
		}
	}

	/**
	 * Pide un lote y guarda sus precios. Las que Scryfall no conoce se guardan sin precio
	 * para no volver a pedirlas hoy. Si el lote falla entero, se parte en dos y se reintenta,
	 * para que un id malo no deje sin precio a las demás.
	 */
	private int lote(List<String> ids, LocalDate hoy, HttpHeaders h) throws InterruptedException {
		List<Map<String, String>> cuerpo = new ArrayList<>();
		for (String id : ids) cuerpo.add(Map.of("id", id));
		try {
			Map r = http.exchange(RequestEntity.post(API).headers(h).body(Map.of("identifiers", cuerpo)), Map.class).getBody();
			Thread.sleep(150);
			List<PrecioDia> guardar = new ArrayList<>();
			for (Object o : (List) r.getOrDefault("data", List.of())) {
				Map c = (Map) o;
				Map p = (Map) c.getOrDefault("prices", Map.of());
				guardar.add(new PrecioDia((String) c.get("id"), hoy, num(p.get("eur")), num(p.get("eur_foil")), num(p.get("eur_etched"))));
			}
			for (Object o : (List) r.getOrDefault("not_found", List.of())) {
				if (o instanceof Map nf && nf.get("id") instanceof String id && Ids.esUuid(id)) guardar.add(new PrecioDia(id, hoy, null, null, null));
			}
			precios.saveAll(guardar);
			return guardar.size();
		} catch (InterruptedException e) {
			throw e;
		} catch (Exception e) {
			Thread.sleep(150);
			if (ids.size() == 1) { log.warn("Precios: Scryfall no acepta {} ({})", ids.get(0), e.getMessage()); return 0; }
			int mitad = ids.size() / 2;
			return lote(ids.subList(0, mitad), hoy, h) + lote(ids.subList(mitad, ids.size()), hoy, h);
		}
	}

	private static Double num(Object v) {
		if (v == null) return null;
		try { return Double.valueOf(v.toString()); } catch (NumberFormatException e) { return null; }
	}
}
