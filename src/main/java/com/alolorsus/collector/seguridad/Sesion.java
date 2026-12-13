package com.alolorsus.collector.seguridad;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.alolorsus.collector.entity.Usuario;

import jakarta.servlet.http.HttpSession;

/** Quién llama, según la sesión. */
public final class Sesion {

	public static final String USUARIO = "usuario";
	public static final String ROL = "rol";

	private Sesion() {}

	public static void abrir(HttpSession s, Usuario u) {
		s.setAttribute(USUARIO, u.getUsername());
		s.setAttribute(ROL, u.getRol());
	}

	public static String usuario(HttpSession s) {
		return s == null ? null : (String) s.getAttribute(USUARIO);
	}

	public static boolean esAdmin(HttpSession s) {
		return s != null && "admin".equals(s.getAttribute(ROL));
	}

	/** Lanza 403 si quien llama no es el dueño ni admin. */
	public static void exigirDueno(HttpSession s, String dueno) {
		String u = usuario(s);
		if (u == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesión");
		if (!u.equals(dueno) && !esAdmin(s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es tuyo");
	}

	public static void exigirAdmin(HttpSession s) {
		if (!esAdmin(s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo administradores");
	}
}
