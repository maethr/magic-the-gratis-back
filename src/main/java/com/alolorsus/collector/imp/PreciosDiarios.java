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
			List<String> faltan = precios.idsGuardados().stream().filter(id -> id != null && id.matches("[0-9a-f-]{36}") && !hechos.contains(id)).toList();
			if (faltan.isEmpty()) return;
			HttpHeaders h = new HttpHeaders();
			h.set(HttpHeaders.USER_AGENT, "MagicTheGratis/1.0 (precios diarios)");
			h.setAccept(List.of(MediaType.APPLICATION_JSON));
			h.setContentType(MediaType.APPLICATION_JSON);
			int guardados = 0;
			for (int i = 0; i < faltan.size(); i += 75) {
				List<Map<String, String>> ids = new ArrayList<>();
				for (String id : faltan.subList(i, Math.min(i + 75, faltan.size()))) ids.add(Map.of("id", id));
				try {
					Map r = http.exchange(RequestEntity.post(API).headers(h).body(Map.of("identifiers", ids)), Map.class).getBody();
					List<PrecioDia> lote = new ArrayList<>();
					for (Object o : (List) r.getOrDefault("data", List.of())) {
						Map c = (Map) o;
						Map p = (Map) c.getOrDefault("prices", Map.of());
						lote.add(new PrecioDia((String) c.get("id"), hoy, num(p.get("eur")), num(p.get("eur_foil")), num(p.get("eur_etched"))));
					}
					precios.saveAll(lote);
					guardados += lote.size();
				} catch (Exception e) {
					log.warn("Precios: falló un lote ({}), sigo con el siguiente", e.getMessage());
				}
				Thread.sleep(150);
			}
			log.info("Precios de {}: {} impresiones guardadas", hoy, guardados);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			enMarcha.set(false);
		}
	}

	private static Double num(Object v) {
		if (v == null) return null;
		try { return Double.valueOf(v.toString()); } catch (NumberFormatException e) { return null; }
	}
}
