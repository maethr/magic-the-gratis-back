package com.alolorsus.collector.controller;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alolorsus.collector.dao.UsuarioDao;
import com.alolorsus.collector.entity.Usuario;
import com.alolorsus.collector.seguridad.Claves;
import com.alolorsus.collector.seguridad.Sesion;
import com.alolorsus.util.JsonMap;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import tools.jackson.databind.ObjectMapper;

/**
 * Entrar con Google. El front recibe de Google un token de identidad (JWT firmado)
 * y lo manda aquí; Google lo valida en su endpoint tokeninfo y comprobamos que
 * va dirigido a nuestro ID de cliente.
 */
@RestController
@RequestMapping("/collector")
public class GoogleController {

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
	private static final ObjectMapper JSON = new ObjectMapper();

	@Value("${google.client-id:}")
	private String clientId;

	@Autowired
	private UsuarioDao usuarios;

	private static Map<String, Object> mensaje(String texto) {
		Map<String, Object> m = new HashMap<>();
		m.put("mensaje", texto);
		return m;
	}

	/** El ID de cliente es público (va en la página); si no hay, el front oculta el botón. */
	@GetMapping("/google/config")
	public Map<String, Object> config() {
		Map<String, Object> r = new HashMap<>();
		r.put("clientId", clientId == null ? "" : clientId);
		return r;
	}

	@PostMapping(value = "/usuarios/google", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> entrar(@RequestBody JsonMap datos, HttpServletRequest req) {
		if (clientId == null || clientId.isBlank()) {
			return new ResponseEntity<>(mensaje("Entrar con Google no está configurado"), HttpStatus.SERVICE_UNAVAILABLE);
		}
		String token = datos.str("credential");
		if (token == null || token.length() > 4096) {
			return new ResponseEntity<>(mensaje("Falta el token de Google"), HttpStatus.BAD_REQUEST);
		}
		Map<?, ?> info;
		try {
			HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(
					"https://oauth2.googleapis.com/tokeninfo?id_token=" + URLEncoder.encode(token, StandardCharsets.UTF_8)))
					.timeout(Duration.ofSeconds(8)).GET().build(), HttpResponse.BodyHandlers.ofString());
			if (r.statusCode() != 200) {
				return new ResponseEntity<>(mensaje("Google no ha aceptado el inicio de sesión"), HttpStatus.UNAUTHORIZED);
			}
			info = JSON.readValue(r.body(), Map.class);
		} catch (Exception e) {
			return new ResponseEntity<>(mensaje("No hemos podido comprobar la cuenta con Google. Inténtalo de nuevo."), HttpStatus.BAD_GATEWAY);
		}

		String aud = str(info.get("aud"));
		String iss = str(info.get("iss"));
		String sub = str(info.get("sub"));
		String email = str(info.get("email"));
		long exp = parseLong(str(info.get("exp")));
		boolean verificado = "true".equals(str(info.get("email_verified")));
		if (!clientId.equals(aud) || !("accounts.google.com".equals(iss) || "https://accounts.google.com".equals(iss))
				|| sub == null || exp * 1000 < System.currentTimeMillis()) {
			return new ResponseEntity<>(mensaje("El inicio de sesión de Google no es válido para esta web"), HttpStatus.UNAUTHORIZED);
		}

		Usuario u = usuarios.findByGoogleId(sub);
		if (u == null && email != null && verificado) {
			Usuario mismoCorreo = usuarios.findFirstByEmailIgnoreCase(email);
			if (mismoCorreo != null && mismoCorreo.isTieneClave()) {
				// El correo de una cuenta con contraseña no está verificado: enlazarla dejaría que quien la
				// creó con un correo ajeno entrase en lo que guarde la víctima. Se pide entrar con la contraseña.
				return new ResponseEntity<>(mensaje("Ya hay una cuenta con este correo. Entra con tu usuario y contraseña."), HttpStatus.CONFLICT);
			}
			if (mismoCorreo != null) {
				// Cuenta creada antes con Google (sin contraseña) y el mismo correo verificado: es la misma persona
				mismoCorreo.setGoogleId(sub);
				u = usuarios.save(mismoCorreo);
			}
		}
		if (u == null) {
			if (email == null || !verificado) {
				return new ResponseEntity<>(mensaje("Tu cuenta de Google no tiene un correo verificado"), HttpStatus.UNAUTHORIZED);
			}
			u = new Usuario();
			u.setUsername(usernameLibre(email));
			u.setPassword(Claves.cifrar(UUID.randomUUID().toString()));
			u.setSinClave(true);
			u.setEmail(email);
			String nombre = str(info.get("name"));
			u.setNombre(nombre == null || nombre.isBlank() ? u.getUsername() : nombre);
			u.setCreateAt(new Date());
			u.setRol("user");
			u.setGoogleId(sub);
			u = usuarios.save(u);
		}

		HttpSession vieja = req.getSession(false);
		if (vieja != null) vieja.invalidate();
		Sesion.abrir(req.getSession(true), u);
		Map<String, Object> r = mensaje("Acceso concedido");
		r.put("usuario", u);
		return ResponseEntity.ok(r);
	}

	/** Usuario a partir del correo: «ana.garcia@gmail.com» → «ana.garcia», o «ana.garcia2» si ya existe. */
	private String usernameLibre(String email) {
		String base = email.split("@")[0].replaceAll("[^A-Za-z0-9_.-]", "");
		if (base.length() < 3) base = (base + "mago").substring(0, Math.max(3, base.length()));
		if (base.length() > 26) base = base.substring(0, 26);
		String u = base;
		for (int i = 2; usuarios.existsById(u); i++) u = base + i;
		return u;
	}

	private static String str(Object o) { return o == null ? null : String.valueOf(o); }

	private static long parseLong(String s) {
		try { return s == null ? 0 : Long.parseLong(s); } catch (NumberFormatException e) { return 0; }
	}
}
