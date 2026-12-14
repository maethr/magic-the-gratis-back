package com.alolorsus.collector.seguridad;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Primera barrera de toda petición:
 * <ul>
 * <li>cabeceras de seguridad en cada respuesta;</li>
 * <li>las peticiones que cambian datos (POST, PUT, PATCH, DELETE) solo se aceptan desde la propia web
 * (cabecera Origin igual al host), contra CSRF;</li>
 * <li>límite de peticiones por IP en ventanas de un minuto, más estricto en entrar, registrarse y borrar
 * la cuenta, y en lo público que llama a webs de fuera (Archidekt) o a la base de cartas.</li>
 * </ul>
 * La IP es la de la conexión; si llega por un proxy local (nginx o el servidor del front), la de X-Forwarded-For.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class Escudo extends OncePerRequestFilter {

	/** Peticiones por minuto y por IP de cada grupo. */
	private static final int LIMITE_CUENTA = 15, LIMITE_FUERA = 60, LIMITE_GENERAL = 600, LIMITE_SCRYFALL = 400, LIMITE_COMANDANTE = 8;

	private final Map<String, AtomicInteger> cuentas = new ConcurrentHashMap<>();
	private volatile long minuto = 0;

	@Override
	protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain cadena) throws ServletException, IOException {
		res.setHeader("X-Content-Type-Options", "nosniff");
		res.setHeader("X-Frame-Options", "DENY");
		res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
		res.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");

		String metodo = req.getMethod();
		boolean cambia = !("GET".equals(metodo) || "HEAD".equals(metodo) || "OPTIONS".equals(metodo));
		if (cambia && !mismoOrigen(req)) {
			responder(res, 403, "Petición rechazada: no viene de esta web");
			return;
		}

		String ruta = req.getRequestURI();
		String grupo; int limite;
		if (ruta.startsWith("/collector/usuarios/login") || ruta.startsWith("/collector/usuarios/google")
				|| (ruta.equals("/collector/usuario") && "POST".equals(metodo)) || ruta.endsWith("/borrar")) {
			grupo = "cuenta"; limite = LIMITE_CUENTA;
		} else if (ruta.startsWith("/collector/publico/archidekt/comandante")) {
			// Cada comandante nuevo lee una docena de mazos en Archidekt: pocas por minuto
			grupo = "comandante"; limite = LIMITE_COMANDANTE;
		} else if (ruta.startsWith("/collector/publico/archidekt") || ruta.startsWith("/mtgdb")) {
			grupo = "fuera"; limite = LIMITE_FUERA;
		} else if (ruta.startsWith("/collector/publico/scryfall/")) {
			grupo = "scryfall"; limite = LIMITE_SCRYFALL;
		} else {
			grupo = "general"; limite = LIMITE_GENERAL;
		}
		if (superado(grupo + "|" + ip(req), limite)) {
			res.setHeader("Retry-After", "60");
			responder(res, 429, "Demasiadas peticiones seguidas. Espera un minuto y vuelve a intentarlo.");
			return;
		}
		cadena.doFilter(req, res);
	}

	/** Sin cabecera Origin (navegadores antiguos, curl) se acepta: la cookie SameSite=Lax cubre ese caso. */
	private static boolean mismoOrigen(HttpServletRequest req) {
		String origen = req.getHeader("Origin");
		if (origen == null || origen.isBlank()) return true;
		try {
			URI o = URI.create(origen);
			String host = req.getHeader("Host");
			String esperado = o.getPort() == -1 ? o.getHost() : o.getHost() + ":" + o.getPort();
			return host != null && host.equalsIgnoreCase(esperado);
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	private boolean superado(String clave, int limite) {
		long ahora = System.currentTimeMillis() / 60_000;
		if (ahora != minuto) {
			// Ventana nueva: se empieza de cero (y la memoria no crece sin fin)
			synchronized (this) { if (ahora != minuto) { cuentas.clear(); minuto = ahora; } }
		}
		return cuentas.computeIfAbsent(clave, k -> new AtomicInteger()).incrementAndGet() > limite;
	}

	static String ip(HttpServletRequest req) {
		String directa = req.getRemoteAddr();
		boolean local = "127.0.0.1".equals(directa) || "0:0:0:0:0:0:0:1".equals(directa) || "::1".equals(directa);
		String reenviada = req.getHeader("X-Forwarded-For");
		if (local && reenviada != null && !reenviada.isBlank()) {
			String[] partes = reenviada.split(",");
			return partes[partes.length - 1].strip();
		}
		return directa;
	}

	private static void responder(HttpServletResponse res, int estado, String mensaje) throws IOException {
		res.setStatus(estado);
		res.setContentType("application/json;charset=UTF-8");
		res.getWriter().write("{\"mensaje\":\"" + mensaje + "\"}");
	}
}
