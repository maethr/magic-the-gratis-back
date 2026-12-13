package com.alolorsus.collector.controller;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alolorsus.collector.entity.Usuario;
import com.alolorsus.collector.seguridad.Claves;
import com.alolorsus.collector.seguridad.Sesion;
import com.alolorsus.collector.service.UsuarioService;
import com.alolorsus.util.JsonMap;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/collector")
public class UsuarioController {

	@Autowired
	private UsuarioService usuarioService;

	/** Las preferencias se guardan tal cual: tienen que ser un objeto JSON de verdad. */
	private static boolean esObjetoJson(String texto) {
		try {
			return new tools.jackson.databind.ObjectMapper().readTree(texto).isObject();
		} catch (RuntimeException e) {
			return false;
		}
	}

	static boolean correoValido(String email) {
		return email != null && email.length() <= 254 && email.matches("[^@\\s<>\"']+@[^@\\s<>\"']+\\.[^@\\s<>\"']+");
	}

	private static Map<String, Object> mensaje(String texto) {
		Map<String, Object> m = new HashMap<>();
		m.put("mensaje", texto);
		return m;
	}

	/* ---------- Sesión ---------- */

	/** Fallos seguidos por usuario: a los 5, la cuenta no admite más intentos durante 15 minutos. */
	private static final Map<String, long[]> FALLOS = new java.util.concurrent.ConcurrentHashMap<>();
	private static final int MAX_FALLOS = 5;
	private static final long BLOQUEO_MS = 15 * 60_000;
	/** Hash con el que se compara si el usuario no existe, para que tarde lo mismo y no delate qué usuarios hay. */
	private static final String HASH_FICTICIO = Claves.cifrar(java.util.UUID.randomUUID().toString());

	@PostMapping(value = "/usuarios/login", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> login(@RequestBody JsonMap datos, HttpServletRequest req) {
		String user = datos.str("username");
		String pass = datos.str("password");
		String clave = user == null ? "" : user.toLowerCase();
		long[] f = FALLOS.get(clave);
		if (f != null && f[0] >= MAX_FALLOS && System.currentTimeMillis() - f[1] < BLOQUEO_MS) {
			return new ResponseEntity<>(mensaje("Demasiados intentos fallidos. Espera 15 minutos y vuelve a probar."), HttpStatus.TOO_MANY_REQUESTS);
		}
		Usuario usuario = user == null ? null : usuarioService.findByUsername(user);
		boolean ok = pass != null && Claves.coincide(pass, usuario == null ? HASH_FICTICIO : usuario.getPassword()) && usuario != null;
		if (!ok) {
			if (FALLOS.size() > 50_000) FALLOS.clear();
			FALLOS.compute(clave, (k, v) -> v == null || System.currentTimeMillis() - v[1] >= BLOQUEO_MS
					? new long[] { 1, System.currentTimeMillis() } : new long[] { v[0] + 1, System.currentTimeMillis() });
			return new ResponseEntity<>(mensaje("Usuario o contraseña incorrectos"), HttpStatus.UNAUTHORIZED);
		}
		FALLOS.remove(clave);
		// Sesión nueva para evitar fijación de sesión
		HttpSession vieja = req.getSession(false);
		if (vieja != null) vieja.invalidate();
		Sesion.abrir(req.getSession(true), usuario);
		Map<String, Object> r = mensaje("Acceso concedido");
		r.put("usuario", usuario);
		return ResponseEntity.ok(r);
	}

	@GetMapping("/sesion")
	public ResponseEntity<?> sesion(HttpServletRequest req) {
		// getSession(false): consultar no crea una sesión anónima (evita llenar la memoria de sesiones vacías)
		String u = Sesion.usuario(req.getSession(false));
		Map<String, Object> r = new HashMap<>();
		r.put("usuario", u == null ? null : usuarioService.findByUsername(u));
		return ResponseEntity.ok(r);
	}

	@PostMapping("/sesion/salir")
	public ResponseEntity<?> salir(HttpServletRequest req) {
		HttpSession s = req.getSession(false);
		if (s != null) s.invalidate();
		return ResponseEntity.ok(mensaje("Sesión cerrada"));
	}

	/* ---------- Usuarios ---------- */

	@GetMapping("/usuarios")
	public List<Usuario> listaDeUsuarios(HttpSession s) {
		Sesion.exigirAdmin(s);
		return this.usuarioService.findAll();
	}

	@GetMapping("/usuarios/page/{pagina}")
	public Page<Usuario> listaDeUsuarios(@PathVariable Integer pagina, HttpSession s) {
		Sesion.exigirAdmin(s);
		return this.usuarioService.findAll(PageRequest.of(pagina, 7));
	}

	@GetMapping("/usuarios/{username}")
	public ResponseEntity<?> getUsuario(@PathVariable String username, HttpSession s) {
		Sesion.exigirDueno(s, username);
		Usuario usuario = this.usuarioService.findByUsername(username);
		if (usuario == null) {
			return new ResponseEntity<>(mensaje("El usuario no existe"), HttpStatus.NOT_FOUND);
		}
		return ResponseEntity.ok(usuario);
	}

	/** Registro: abre sesión con la cuenta nueva. */
	@PostMapping(value = "/usuario", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> create(@RequestBody JsonMap datos, HttpServletRequest req) {
		String username = datos.str("username");
		String password = datos.str("password");
		String email = datos.str("email");
		String nombre = datos.str("nombre");

		if (username == null || username.isBlank() || password == null || email == null || email.isBlank()) {
			return new ResponseEntity<>(mensaje("Faltan datos del usuario"), HttpStatus.BAD_REQUEST);
		}
		if (!username.matches("[A-Za-z0-9_.-]{3,30}")) {
			return new ResponseEntity<>(mensaje("El usuario solo admite letras, números, punto, guion y guion bajo (3 a 30)"), HttpStatus.BAD_REQUEST);
		}
		if (password.length() < 8 || password.length() > 200) {
			return new ResponseEntity<>(mensaje("La contraseña necesita al menos 8 caracteres"), HttpStatus.BAD_REQUEST);
		}
		if (!correoValido(email)) {
			return new ResponseEntity<>(mensaje("Escribe un correo válido"), HttpStatus.BAD_REQUEST);
		}
		if (nombre != null && nombre.length() > 80) {
			return new ResponseEntity<>(mensaje("El nombre admite como mucho 80 caracteres"), HttpStatus.BAD_REQUEST);
		}
		if (usuarioService.findByUsername(username) != null) {
			return new ResponseEntity<>(mensaje("El usuario ya existe"), HttpStatus.PRECONDITION_FAILED);
		}

		Usuario usuario = new Usuario();
		usuario.setUsername(username);
		usuario.setPassword(Claves.cifrar(password));
		usuario.setEmail(email);
		usuario.setNombre(nombre == null || nombre.isBlank() ? username : nombre);
		usuario.setCreateAt(new Date());
		usuario.setRol("user");
		Usuario creado = usuarioService.save(usuario);

		// Sesión nueva para evitar fijación de sesión (igual que al entrar)
		HttpSession vieja = req.getSession(false);
		if (vieja != null) vieja.invalidate();
		Sesion.abrir(req.getSession(true), creado);
		return new ResponseEntity<>(creado, HttpStatus.CREATED);
	}

	@PostMapping(value = "/usuario/{username}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> update(@PathVariable String username, @RequestBody JsonMap datos, HttpSession s) {
		Sesion.exigirDueno(s, username);
		Usuario usuario = usuarioService.findByUsername(username);
		if (usuario == null) {
			return new ResponseEntity<>(mensaje("El usuario no existe"), HttpStatus.NOT_FOUND);
		}
		String password = datos.str("password");
		if (password != null && !password.isEmpty()) {
			if (password.length() < 8) {
				return new ResponseEntity<>(mensaje("La contraseña necesita al menos 8 caracteres"), HttpStatus.BAD_REQUEST);
			}
			// Cambiar la propia contraseña exige la actual (salvo cuentas de Google que aún no tienen)
			boolean propia = username.equals(Sesion.usuario(s));
			if (propia && usuario.isTieneClave()) {
				String actual = datos.str("passwordActual");
				if (actual == null || !Claves.coincide(actual, usuario.getPassword())) {
					return new ResponseEntity<>(mensaje("La contraseña actual no es correcta"), HttpStatus.FORBIDDEN);
				}
			}
			usuario.setPassword(Claves.cifrar(password));
			usuario.setSinClave(false);
		}
		String email = datos.str("email");
		if (email != null) {
			if (!correoValido(email)) return new ResponseEntity<>(mensaje("Escribe un correo válido"), HttpStatus.BAD_REQUEST);
			usuario.setEmail(email);
		}
		String nombre = datos.str("nombre");
		if (nombre != null) {
			if (nombre.isBlank() || nombre.length() > 80) return new ResponseEntity<>(mensaje("El nombre tiene que tener entre 1 y 80 caracteres"), HttpStatus.BAD_REQUEST);
			usuario.setNombre(nombre);
		}
		String avatar = datos.str("avatar");
		if (avatar != null) usuario.setAvatar(avatar.matches("[0-9a-f-]{36}") ? avatar : null);
		String prefs = datos.str("preferencias");
		if (prefs != null && prefs.length() <= 4000 && esObjetoJson(prefs)) usuario.setPreferencias(prefs);
		return ResponseEntity.ok(usuarioService.save(usuario));
	}

	@Autowired
	private com.alolorsus.collector.dao.AlbumDao albumDao;
	@Autowired
	private com.alolorsus.collector.dao.CartaDao cartaDao;

	/**
	 * Borrar tu propia cuenta con todo lo que guarda: álbumes, mazos, listas y copias.
	 * Pide la contraseña (o, en cuentas de Google sin contraseña, escribir el nombre de usuario).
	 */
	@PostMapping(value = "/usuario/{username}/borrar", consumes = MediaType.APPLICATION_JSON_VALUE)
	@org.springframework.transaction.annotation.Transactional("albumTransactionManager")
	public ResponseEntity<?> borrarCuenta(@PathVariable String username, @RequestBody JsonMap datos, HttpServletRequest req) {
		HttpSession s = req.getSession(false);
		if (s == null || !username.equals(Sesion.usuario(s))) {
			return new ResponseEntity<>(mensaje("Solo puedes borrar tu propia cuenta"), HttpStatus.FORBIDDEN);
		}
		Usuario u = usuarioService.findByUsername(username);
		if (u == null) return new ResponseEntity<>(mensaje("El usuario no existe"), HttpStatus.NOT_FOUND);
		boolean ok = u.isTieneClave()
				? datos.str("password") != null && Claves.coincide(datos.str("password"), u.getPassword())
				: username.equals(datos.str("confirmacion"));
		if (!ok) {
			return new ResponseEntity<>(mensaje(u.isTieneClave() ? "La contraseña no es correcta" : "Escribe tu nombre de usuario para confirmar"), HttpStatus.FORBIDDEN);
		}
		borrarTodo(username);
		s.invalidate();
		return ResponseEntity.ok(mensaje("Cuenta borrada"));
	}

	private void borrarTodo(String username) {
		Usuario u = usuarioService.findByUsername(username);
		if (u == null) return;
		cartaDao.deleteAll(cartaDao.findAllByUsuario(username));
		cartaDao.flush();
		albumDao.deleteAll(albumDao.findByUsuario(u));
		albumDao.flush();
		usuarioService.delete(username);
	}
}
