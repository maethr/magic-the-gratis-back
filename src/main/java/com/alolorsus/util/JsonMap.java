package com.alolorsus.util;

import java.util.LinkedHashMap;

@SuppressWarnings("rawtypes")
public class JsonMap extends LinkedHashMap {
	
	public JsonMap json(String key) {
		return super.get(key) instanceof JsonMap j ? j : null;
	}
	
	/** El valor como texto, o null si falta o no es texto (un número o una lista no rompen la petición). */
	public String str(String key) {
		return super.get(key) instanceof String s ? s : null;
	}
	
	private static final long serialVersionUID = 1L;
}
