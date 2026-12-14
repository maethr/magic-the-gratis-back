package com.alolorsus.collector.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alolorsus.collector.scryfall.ScryfallIntermediario;

import jakarta.servlet.http.HttpServletRequest;

/**
 * La API de Scryfall a través de este servidor (con caché). Pública: son datos públicos de cartas.
 * Solo lectura y solo las rutas que usa la web.
 */
@RestController
@RequestMapping("/collector/publico/scryfall")
public class ScryfallController {

	private static final String PREFIJO = "/collector/publico/scryfall/";
	private final ScryfallIntermediario scryfall;

	public ScryfallController(ScryfallIntermediario scryfall) {
		this.scryfall = scryfall;
	}

	@GetMapping("/**")
	public ResponseEntity<String> leer(HttpServletRequest req) {
		String ruta = ruta(req);
		String consulta = req.getQueryString();
		if (ruta == null || !ScryfallIntermediario.RUTAS_GET.matcher(ruta).matches()
				|| (consulta != null && (consulta.length() > 2000 || consulta.matches(".*[\\r\\n#].*")))) {
			return error(400, "Ruta no admitida");
		}
		return responder(scryfall.get(ruta, consulta));
	}

	@PostMapping("/cards/collection")
	public ResponseEntity<String> coleccion(@RequestBody String cuerpo) {
		if (cuerpo == null || cuerpo.length() > 64 * 1024 || !cuerpo.trim().startsWith("{")) return error(400, "Petición no válida");
		return responder(scryfall.post(ScryfallIntermediario.RUTA_POST, cuerpo));
	}

	private static String ruta(HttpServletRequest req) {
		String uri = req.getRequestURI();
		return uri.startsWith(PREFIJO) ? uri.substring(PREFIJO.length()) : null;
	}

	private static ResponseEntity<String> responder(ScryfallIntermediario.Respuesta r) {
		return ResponseEntity.status(r.estado()).contentType(MediaType.APPLICATION_JSON)
				.header("X-Cache", r.origen())
				.header("Cache-Control", r.estado() == 200 ? "public, max-age=1800" : "no-store")
				.body(r.cuerpo());
	}

	private static ResponseEntity<String> error(int estado, String mensaje) {
		return ResponseEntity.status(estado).contentType(MediaType.APPLICATION_JSON)
				.body("{\"object\":\"error\",\"details\":\"" + mensaje + "\"}");
	}
}
