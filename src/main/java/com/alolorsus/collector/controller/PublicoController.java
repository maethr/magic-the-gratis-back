package com.alolorsus.collector.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.alolorsus.collector.dao.AlbumDao;
import com.alolorsus.collector.dao.CartaDao;
import com.alolorsus.collector.entity.Album;

/**
 * Álbumes y mazos compartidos por enlace: se ven sin sesión, solo si su dueño los hizo públicos.
 * No devuelve el correo ni ningún dato de la cuenta salvo el nombre de usuario.
 */
@RestController
@RequestMapping("/collector/publico")
public class PublicoController {

	private final AlbumDao albumes;
	private final CartaDao cartas;

	public PublicoController(AlbumDao albumes, CartaDao cartas) {
		this.albumes = albumes;
		this.cartas = cartas;
	}

	@GetMapping("/{enlace}")
	public Map<String, Object> ver(@PathVariable String enlace) {
		if (enlace == null || !enlace.matches("[A-Za-z0-9]{8,40}")) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		Album a = albumes.findByEnlace(enlace);
		if (a == null || !a.isPublico()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		Map<String, Object> r = new HashMap<>();
		r.put("nombre", a.getNombre());
		r.put("tipo", a.getTipo());
		r.put("formato", a.getFormato());
		r.put("descripcion", a.getDescripcion());
		r.put("portada", a.getPortada());
		r.put("cambio", a.isCambio());
		r.put("usuario", a.getUsuario() != null ? a.getUsuario().getUsername() : null);
		List<Map<String, Object>> copias = cartas.findAllByAlbum(a).stream().map(c -> {
			Map<String, Object> m = new HashMap<>();
			m.put("id", c.getId());
			m.put("scryfallId", c.getScryfallId());
			m.put("cantidad", c.getCantidad());
			m.put("acabado", c.getAcabado());
			m.put("estado", c.getEstado());
			m.put("idioma", c.getIdioma());
			m.put("zona", c.getZona());
			m.put("nombre", c.getNombre());
			m.put("oracleId", c.getOracleId());
			return m;
		}).toList();
		r.put("copias", copias);
		return r;
	}
}
