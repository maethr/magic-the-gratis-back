package com.alolorsus.collector.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.alolorsus.collector.entity.Album;
import com.alolorsus.collector.entity.Carta;
import com.alolorsus.collector.entity.Usuario;
import com.alolorsus.collector.service.AlbumService;
import com.alolorsus.collector.service.UsuarioService;
import com.alolorsus.collector.seguridad.Sesion;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/collector")
public class AlbumController {

	@Autowired
	private AlbumService albumService;

	@Autowired
	private UsuarioService usuarioService;

	@GetMapping("/album/{id}")
	public ResponseEntity<Object> getAlbum(@PathVariable Integer id, HttpSession sesion) {

		// Obtener la página
		Album album = albumService.getAlbum(id);

		// Si el album no se ha podido obtener
		if (album == null) {
			String respuesta = "No existe el album solicitado";
			return new ResponseEntity<>(respuesta, HttpStatus.NOT_FOUND);
		}
		Sesion.exigirDueno(sesion, album.getUsuario().getUsername());

		// Si todo OK
		return new ResponseEntity<>(album, HttpStatus.OK);
	}

	@GetMapping("/user/{user}/albums")
	public ResponseEntity<Object> getAlbumsFromUsuario(@PathVariable String user,
			@Nullable @RequestParam Integer page, HttpSession sesion) {

		// Si el usuario no existe
		Sesion.exigirDueno(sesion, user);
		Usuario usuario = usuarioService.findByUsername(user);
		if (usuario == null) {
			String respuesta = "El usuario no existe";
			return new ResponseEntity<>(respuesta, HttpStatus.PRECONDITION_FAILED);
		}

		// Obtener la página
		Page<Album> albums = albumService.getAlbumsFromUser(usuario, page);

		// Si el album no se ha podido obtener
		if (albums == null) {
			String respuesta = "No existen los albums solicitados";
			return new ResponseEntity<>(respuesta, HttpStatus.NOT_FOUND);
		}

		// Si todo OK
		return new ResponseEntity<>(albums, HttpStatus.OK);
	}
	
	@GetMapping("/user/{user}/albums/all")
	public ResponseEntity<Object> getAllAlbumsFromUsuario(@PathVariable String user, HttpSession sesion) {

		// Si el usuario no existe
		Sesion.exigirDueno(sesion, user);
		Usuario usuario = usuarioService.findByUsername(user);
		if (usuario == null) {
			String respuesta = "El usuario no existe";
			return new ResponseEntity<>(respuesta, HttpStatus.PRECONDITION_FAILED);
		}

		// Obtener la lista
		List<Album> albums = albumService.getAllAlbumsFromUser(usuario);

		// Si el album no se ha podido obtener
		if (albums == null) {
			String respuesta = "No existen los albums solicitados";
			return new ResponseEntity<>(respuesta, HttpStatus.NOT_FOUND);
		}

		// Si todo OK
		return new ResponseEntity<>(albums, HttpStatus.OK);
	}

	@GetMapping("/user/{user}/albums/num")
	public ResponseEntity<Object> countAlbumsFromUsuario(@PathVariable String user, HttpSession sesion) {

		// Si el usuario no existe
		Sesion.exigirDueno(sesion, user);
		Usuario usuario = usuarioService.findByUsername(user);
		if (usuario == null) {
			String respuesta = "El usuario no existe";
			return new ResponseEntity<>(respuesta, HttpStatus.PRECONDITION_FAILED);
		}

		Integer n = albumService.countAlbumsFromUser(usuario);

		return new ResponseEntity<>(n, HttpStatus.OK);
	}
	
	

}
