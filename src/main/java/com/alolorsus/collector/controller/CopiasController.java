package com.alolorsus.collector.controller;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alolorsus.collector.dao.AlbumDao;
import com.alolorsus.collector.dao.CartaDao;
import com.alolorsus.collector.entity.Album;
import com.alolorsus.collector.entity.Carta;
import com.alolorsus.collector.seguridad.Sesion;

import jakarta.servlet.http.HttpSession;

/** Copias con cantidad, acabado, estado e idioma; edición de álbumes y mazos. */
@RestController
@RequestMapping("/collector")
public class CopiasController {

	static final Set<String> ACABADOS = Set.of("normal", "foil", "etched");
	static final Set<String> ESTADOS = Set.of("MT", "NM", "EX", "GD", "LP", "PL", "PO");
	static final Set<String> ZONAS = Set.of("principal", "banquillo", "comandante", "companero");
	static final Set<String> TIPOS = Set.of("album", "deseos", "mazo");
	static final Set<String> FORMATOS = Set.of("standard", "pioneer", "modern", "legacy", "vintage", "pauper",
			"commander", "brawl", "standardbrawl", "limitado", "libre");

	private final AlbumDao albums;
	private final CartaDao cartas;
	private final com.alolorsus.collector.dao.UsuarioDao usuarios;

	public CopiasController(AlbumDao albums, CartaDao cartas, com.alolorsus.collector.dao.UsuarioDao usuarios) {
		this.albums = albums;
		this.cartas = cartas;
		this.usuarios = usuarios;
	}

	private Album propio(Integer id, HttpSession s) {
		Album a = albums.findById(id).orElse(null);
		if (a == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el álbum");
		Sesion.exigirDueno(s, a.getUsuario().getUsername());
		return a;
	}

	private static boolean en(Set<String> conjunto, String v) {
		return v != null && conjunto.contains(v);
	}

	private static String texto(Map<String, Object> d, String k) {
		Object v = d.get(k);
		return v == null ? null : v.toString().trim();
	}

	private static Integer numero(Map<String, Object> d, String k) {
		Object v = d.get(k);
		if (v == null) return null;
		if (v instanceof Number n) return n.intValue();
		try { return Integer.parseInt(v.toString().trim()); } catch (NumberFormatException e) { return null; }
	}

	/** Todas las copias del usuario, en formato ligero: para el valor, las marcas y los mazos. */
	@GetMapping("/user/{user}/copias")
	public List<Carta> copiasDeUsuario(@PathVariable String user, HttpSession s) {
		Sesion.exigirDueno(s, user);
		return cartas.findAllByUsuario(user);
	}

	@GetMapping("/album/{id}/copias")
	public List<Carta> copiasDeAlbum(@PathVariable Integer id, HttpSession s) {
		return cartas.findAllByAlbum(propio(id, s));
	}

	/**
	 * Añade una o varias copias. Si ya hay una copia idéntica, suma la cantidad.
	 * Cuerpo: scryfallId, cantidad, acabado, estado, idioma, zona, nombre, oracleId.
	 */
	@PostMapping("/album/{id}/copias")
	@Transactional
	public ResponseEntity<?> anadir(@PathVariable Integer id, @RequestBody Map<String, Object> d, HttpSession s) {
		Album album = propio(id, s);
		Carta nueva = desdeDatos(d);
		if (nueva.getScryfallId() == null || nueva.getScryfallId().isBlank()) {
			return ResponseEntity.badRequest().body(Map.of("mensaje", "Falta la carta"));
		}
		return ResponseEntity.ok(sumar(album, nueva));
	}

	/** Varias de golpe (importar listas o mazos). Cuerpo: { copias: [ ... ] } */
	@PostMapping("/album/{id}/copias/lote")
	@Transactional
	@SuppressWarnings("unchecked")
	public ResponseEntity<?> anadirLote(@PathVariable Integer id, @RequestBody Map<String, Object> d, HttpSession s) {
		Album album = propio(id, s);
		Object lista = d.get("copias");
		if (!(lista instanceof List<?> l) || l.size() > 5000) {
			return ResponseEntity.badRequest().body(Map.of("mensaje", "Lista vacía o demasiado grande (máximo 5000 líneas)"));
		}
		int n = 0;
		for (Object o : l) {
			if (o instanceof Map<?, ?> m) {
				Carta c = desdeDatos((Map<String, Object>) m);
				if (c.getScryfallId() != null && !c.getScryfallId().isBlank()) { sumar(album, c); n += c.getCantidad(); }
			}
		}
		return ResponseEntity.ok(Map.of("anadidas", n));
	}

	private Carta desdeDatos(Map<String, Object> d) {
		Carta c = new Carta();
		String sid = texto(d, "scryfallId");
		// Solo ids de Scryfall de verdad: luego se usan para pedir la carta a su API
		c.setScryfallId(com.alolorsus.collector.seguridad.Ids.esUuid(sid) ? sid : null);
		Integer cant = numero(d, "cantidad");
		c.setCantidad(cant == null ? 1 : Math.max(1, Math.min(cant, 999)));
		String acabado = texto(d, "acabado");
		c.setAcabado(en(ACABADOS, acabado) ? acabado : "normal");
		String estado = texto(d, "estado");
		c.setEstado(en(ESTADOS, estado) ? estado : "NM");
		String idioma = texto(d, "idioma");
		c.setIdioma(idioma != null && idioma.matches("[a-z]{2,3}") ? idioma : "en");
		String zona = texto(d, "zona");
		c.setZona(en(ZONAS, zona) ? zona : "principal");
		String nombre = texto(d, "nombre");
		c.setNombre(nombre == null ? null : nombre.substring(0, Math.min(200, nombre.length())));
		String oracle = texto(d, "oracleId");
		c.setOracleId(com.alolorsus.collector.seguridad.Ids.esUuid(oracle) ? oracle : null);
		return c;
	}

	private Carta sumar(Album album, Carta nueva) {
		for (Carta c : cartas.findCopias(album, nueva.getScryfallId())) {
			if (c.getAcabado().equals(nueva.getAcabado()) && c.getEstado().equals(nueva.getEstado())
					&& c.getIdioma().equals(nueva.getIdioma()) && c.getZona().equals(nueva.getZona())) {
				c.setCantidad(c.getCantidad() + nueva.getCantidad());
				if (c.getNombre() == null) c.setNombre(nueva.getNombre());
				if (c.getOracleId() == null) c.setOracleId(nueva.getOracleId());
				return cartas.save(c);
			}
		}
		nueva.setAlbum(album);
		nueva.setFechaAlta(new Date());
		return cartas.save(nueva);
	}

	/** Cambia cantidad, acabado, estado, idioma, zona, impresión o nota, o la mueve a otro álbum. Cantidad 0 la borra. */
	@PatchMapping("/carta/{id}")
	@Transactional
	public ResponseEntity<?> editar(@PathVariable Integer id, @RequestBody Map<String, Object> d, HttpSession s) {
		Carta c = cartas.findById(id).orElse(null);
		if (c == null) return ResponseEntity.notFound().build();
		Sesion.exigirDueno(s, c.getAlbum().getUsuario().getUsername());

		Integer cant = numero(d, "cantidad");
		if (cant != null && cant <= 0) {
			cartas.delete(c);
			return ResponseEntity.ok(Map.of("borrada", true));
		}
		if (cant != null) c.setCantidad(Math.min(cant, 999));
		String v;
		if ((v = texto(d, "acabado")) != null && en(ACABADOS, v)) c.setAcabado(v);
		if ((v = texto(d, "estado")) != null && en(ESTADOS, v)) c.setEstado(v);
		if ((v = texto(d, "idioma")) != null && v.matches("[a-z]{2,3}")) c.setIdioma(v);
		if ((v = texto(d, "zona")) != null && en(ZONAS, v) && !v.equals(c.getZona()) && texto(d, "impresion") == null) {
			// Mover solo algunas copias a otra zona (p. ej. 1 de 4 al banquillo)
			Integer separar = numero(d, "separar");
			if (separar != null && separar > 0 && separar < c.getCantidad()) {
				c.setCantidad(c.getCantidad() - separar);
				cartas.save(c);
				Carta parte = new Carta();
				parte.setScryfallId(c.getScryfallId()); parte.setCantidad(separar); parte.setAcabado(c.getAcabado());
				parte.setEstado(c.getEstado()); parte.setIdioma(c.getIdioma()); parte.setZona(v);
				parte.setNombre(c.getNombre()); parte.setOracleId(c.getOracleId());
				return ResponseEntity.ok(sumar(c.getAlbum(), parte));
			}
			c.setZona(v);
		}
		if (d.containsKey("nota")) {
			Object n = d.get("nota");
			String nota = n instanceof String t ? t.strip().replaceAll("\\s+", " ") : "";
			c.setNota(nota.isEmpty() ? null : nota.substring(0, Math.min(140, nota.length())));
		}
		if ((v = texto(d, "nombre")) != null && c.getNombre() == null) c.setNombre(v.substring(0, Math.min(200, v.length())));
		if ((v = texto(d, "oracleId")) != null && c.getOracleId() == null && com.alolorsus.collector.seguridad.Ids.esUuid(v)) c.setOracleId(v);

		// Cambiar la impresión (el arte): de todas las copias o solo de «separar» de ellas
		String impresion = texto(d, "impresion");
		if (com.alolorsus.collector.seguridad.Ids.esUuid(impresion) && !impresion.equals(c.getScryfallId())) {
			Integer separar = numero(d, "separar");
			int n = separar != null && separar > 0 && separar < c.getCantidad() ? separar : c.getCantidad();
			Carta otra = new Carta();
			otra.setScryfallId(impresion); otra.setCantidad(n); otra.setAcabado(c.getAcabado());
			otra.setEstado(c.getEstado()); otra.setIdioma(c.getIdioma()); otra.setZona(c.getZona());
			otra.setNombre(c.getNombre()); otra.setOracleId(c.getOracleId());
			if (n < c.getCantidad()) { c.setCantidad(c.getCantidad() - n); cartas.save(c); }
			else { cartas.delete(c); cartas.flush(); }
			return ResponseEntity.ok(sumar(c.getAlbum(), otra));
		}

		Integer destino = numero(d, "album");
		if (destino != null && !Objects.equals(destino, c.getAlbumId())) {
			Album otro = propio(destino, s);
			Integer cuantas = numero(d, "mover");
			if (cuantas != null && cuantas > 0 && cuantas < c.getCantidad()) {
				// Mover solo parte de las copias
				c.setCantidad(c.getCantidad() - cuantas);
				cartas.save(c);
				Carta parte = new Carta();
				parte.setScryfallId(c.getScryfallId()); parte.setCantidad(cuantas); parte.setAcabado(c.getAcabado());
				parte.setEstado(c.getEstado()); parte.setIdioma(c.getIdioma()); parte.setZona("principal");
				parte.setNombre(c.getNombre()); parte.setOracleId(c.getOracleId());
				return ResponseEntity.ok(sumar(otro, parte));
			}
			cartas.delete(c);
			Carta movida = new Carta();
			movida.setScryfallId(c.getScryfallId()); movida.setCantidad(c.getCantidad()); movida.setAcabado(c.getAcabado());
			movida.setEstado(c.getEstado()); movida.setIdioma(c.getIdioma()); movida.setZona("principal");
			movida.setNombre(c.getNombre()); movida.setOracleId(c.getOracleId());
			return ResponseEntity.ok(sumar(otro, movida));
		}
		return ResponseEntity.ok(cartas.save(c));
	}

	/** Edita nombre, portada, descripción, tipo, formato o visibilidad. */
	@PatchMapping("/album/{id}")
	public ResponseEntity<?> editarAlbum(@PathVariable Integer id, @RequestBody Map<String, Object> d, HttpSession s) {
		Album a = propio(id, s);
		String v;
		if ((v = texto(d, "nombre")) != null && !v.isBlank()) a.setNombre(v.length() > 80 ? v.substring(0, 80) : v);
		if (d.containsKey("portada")) {
			// La portada es el id de Scryfall de una carta; cualquier otra cosa se descarta
			String portada = texto(d, "portada");
			a.setPortada(com.alolorsus.collector.seguridad.Ids.esUuid(portada) ? portada : null);
		}
		if (d.containsKey("descripcion")) {
			v = texto(d, "descripcion");
			a.setDescripcion(v != null && v.length() > 600 ? v.substring(0, 600) : v);
		}
		if ((v = texto(d, "tipo")) != null && en(TIPOS, v)) a.setTipo(v);
		if ((v = texto(d, "formato")) != null && en(FORMATOS, v)) a.setFormato(v);
		if (d.get("cambio") instanceof Boolean c) a.setCambio(c);
		if (d.get("publico") instanceof Boolean b) {
			a.setPublico(b);
			if (b && a.getEnlace() == null) a.setEnlace(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
		}
		return ResponseEntity.ok(albums.save(a));
	}

	/** Crea un álbum, una lista de deseos o un mazo. Cuerpo: nombre, tipo, formato, descripcion. */
	@PostMapping("/albums")
	public ResponseEntity<?> crear(@RequestBody Map<String, Object> d, HttpSession s) {
		String user = Sesion.usuario(s);
		var usuario = usuarios.findById(user).orElseThrow();
		Album a = new Album();
		String nombre = texto(d, "nombre");
		a.setNombre(nombre == null || nombre.isBlank() ? "Sin nombre" : (nombre.length() > 80 ? nombre.substring(0, 80) : nombre));
		a.setUsuario(usuario);
		a.setJuego(com.alolorsus.collector.entity.Juego.Magic);
		String tipo = texto(d, "tipo");
		a.setTipo(en(TIPOS, tipo) ? tipo : "album");
		String formato = texto(d, "formato");
		if ("mazo".equals(a.getTipo())) a.setFormato(en(FORMATOS, formato) ? formato : "libre");
		String descripcion = texto(d, "descripcion");
		a.setDescripcion(descripcion == null ? null : descripcion.substring(0, Math.min(600, descripcion.length())));
		return new ResponseEntity<>(albums.save(a), HttpStatus.CREATED);
	}

	@DeleteMapping("/album/{id}")
	@Transactional
	public ResponseEntity<?> borrarAlbum(@PathVariable Integer id, HttpSession s) {
		Album a = propio(id, s);
		cartas.deleteAll(cartas.findAllByAlbum(a));
		albums.delete(a);
		return ResponseEntity.ok(Map.of("mensaje", "Álbum borrado"));
	}
}
