package com.alolorsus.collector.controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.alolorsus.collector.dao.CartaDao;
import com.alolorsus.collector.dao.PrecioDiaDao;
import com.alolorsus.collector.entity.Carta;
import com.alolorsus.collector.entity.PrecioDia;
import com.alolorsus.collector.seguridad.Sesion;

import jakarta.servlet.http.HttpSession;

/** Historia de precios: de la colección de cada uno y de cada carta. */
@RestController
@RequestMapping("/collector")
public class PreciosController {

	private final PrecioDiaDao precios;
	private final CartaDao cartas;

	public PreciosController(PrecioDiaDao precios, CartaDao cartas) {
		this.precios = precios;
		this.cartas = cartas;
	}

	/** Copias que cuentan como tuyas: las de los álbumes (no las de mazos ni las listas de deseos). */
	private List<Carta> propias(String user) {
		return cartas.findAllByUsuario(user).stream().filter(c -> "album".equals(c.getAlbum().getTipo())).toList();
	}

	/**
	 * Valor de lo que tienes hoy, día a día, con los precios de cada día.
	 * Respuesta: [{ fecha, valor }]
	 */
	@GetMapping("/user/{user}/precios/historia")
	public List<Map<String, Object>> historia(@PathVariable String user, @RequestParam(defaultValue = "90") int dias, HttpSession s) {
		Sesion.exigirDueno(s, user);
		List<Carta> mias = propias(user);
		if (mias.isEmpty()) return List.of();
		Map<String, List<Carta>> porId = mias.stream().collect(Collectors.groupingBy(Carta::getScryfallId));
		TreeMap<LocalDate, Double> valor = new TreeMap<>();
		for (PrecioDia p : precios.desde(porId.keySet(), LocalDate.now().minusDays(Math.min(Math.max(dias, 1), 400)))) {
			double v = 0;
			for (Carta c : porId.get(p.getScryfallId())) {
				Double e = p.segun(c.getAcabado());
				if (e != null) v += e * c.getCantidad();
			}
			valor.merge(p.getFecha(), v, Double::sum);
		}
		List<Map<String, Object>> r = new ArrayList<>();
		valor.forEach((f, v) -> r.add(Map.of("fecha", f.toString(), "valor", Math.round(v * 100) / 100.0)));
		return r;
	}

	/**
	 * Cartas tuyas cuyo precio ha cambiado: el primer precio guardado desde hace «dias» frente al último.
	 * Respuesta: [{ scryfallId, acabado, antes, ahora, desde }]
	 */
	@GetMapping("/user/{user}/precios/cambios")
	public List<Map<String, Object>> cambios(@PathVariable String user, @RequestParam(defaultValue = "7") int dias, HttpSession s) {
		Sesion.exigirDueno(s, user);
		List<Carta> mias = propias(user);
		if (mias.isEmpty()) return List.of();
		Set<String> ids = mias.stream().map(Carta::getScryfallId).collect(Collectors.toSet());
		Map<String, List<PrecioDia>> porId = precios.desde(ids, LocalDate.now().minusDays(Math.min(Math.max(dias, 1), 90)))
				.stream().collect(Collectors.groupingBy(PrecioDia::getScryfallId));
		Map<String, Map<String, Object>> r = new LinkedHashMap<>();
		for (Carta c : mias) {
			List<PrecioDia> h = porId.get(c.getScryfallId());
			if (h == null || h.size() < 2) continue;
			PrecioDia a = h.get(0), b = h.get(h.size() - 1);
			Double antes = a.segun(c.getAcabado()), ahora = b.segun(c.getAcabado());
			if (antes == null || ahora == null || antes.equals(ahora)) continue;
			Map<String, Object> m = new HashMap<>();
			m.put("scryfallId", c.getScryfallId());
			m.put("acabado", c.getAcabado());
			m.put("antes", antes);
			m.put("ahora", ahora);
			m.put("desde", a.getFecha().toString());
			r.putIfAbsent(c.getScryfallId() + c.getAcabado(), m);
		}
		return new ArrayList<>(r.values());
	}

	/** Precios guardados de una impresión (hasta un año). Respuesta: [{ fecha, eur, eurFoil, eurEtched }] */
	@GetMapping("/precios/{scryfallId}")
	public List<Map<String, Object>> deCarta(@PathVariable String scryfallId) {
		if (!com.alolorsus.collector.seguridad.Ids.esUuid(scryfallId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		List<Map<String, Object>> r = new ArrayList<>();
		for (PrecioDia p : precios.deCarta(scryfallId, LocalDate.now().minusDays(365))) {
			Map<String, Object> m = new HashMap<>();
			m.put("fecha", p.getFecha().toString());
			m.put("eur", p.getEur());
			m.put("eurFoil", p.getEurFoil());
			m.put("eurEtched", p.getEurEtched());
			r.add(m);
		}
		return r;
	}
}
