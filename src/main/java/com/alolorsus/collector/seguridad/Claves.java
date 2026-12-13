package com.alolorsus.collector.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Contraseñas guardadas como BCrypt(MD5(clave)).
 * El MD5 previo permite migrar de golpe los hashes MD5 antiguos sin esperar
 * a que cada usuario vuelva a entrar.
 */
public final class Claves {

	private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder(11);

	private Claves() {}

	public static String md5(String texto) {
		try {
			byte[] d = MessageDigest.getInstance("MD5").digest(texto.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(d);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	public static String cifrar(String clave) {
		return BCRYPT.encode(md5(clave));
	}

	/** Para migrar: el valor guardado ya es un MD5. */
	public static String cifrarMd5(String md5) {
		return BCRYPT.encode(md5);
	}

	public static boolean coincide(String clave, String guardada) {
		return guardada != null && esBcrypt(guardada) && BCRYPT.matches(md5(clave), guardada);
	}

	public static boolean esBcrypt(String valor) {
		return valor != null && valor.startsWith("$2");
	}
}
