package com.alolorsus.collector.seguridad;

import java.util.regex.Pattern;

/** Ids de Scryfall: solo UUID bien formados (Scryfall rechaza el lote entero si uno no lo es). */
public final class Ids {
	private static final Pattern UUID = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

	private Ids() { }

	public static boolean esUuid(String s) {
		return s != null && UUID.matcher(s).matches();
	}
}
