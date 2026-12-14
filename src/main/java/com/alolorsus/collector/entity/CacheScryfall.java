package com.alolorsus.collector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Respuesta de Scryfall guardada por el servidor: así la web no depende de que Scryfall conteste
 * al navegador en cada visita. La clave es un resumen (SHA-256) de la petición.
 */
@Entity(name = "cache_scryfall")
@Table(name = "cache_scryfall", indexes = { @Index(columnList = "caduca"), @Index(columnList = "usada") })
public class CacheScryfall {

	@Id
	@Column(length = 64)
	private String clave;
	/** Ruta y consulta pedidas a Scryfall (sin el host), para poder refrescarla. */
	@Column(length = 2100, nullable = false)
	private String ruta;
	/** Cuerpo de la petición, solo en las POST (cards/collection). */
	@Column(columnDefinition = "MEDIUMTEXT")
	private String cuerpoPeticion;
	@Column(nullable = false)
	private int estado;
	@Column(columnDefinition = "LONGTEXT", nullable = false)
	private String respuesta;
	@Column(nullable = false)
	private Instant caduca;
	@Column(nullable = false)
	private Instant usada;

	public CacheScryfall() { }

	public String getClave() { return clave; }
	public void setClave(String clave) { this.clave = clave; }
	public String getRuta() { return ruta; }
	public void setRuta(String ruta) { this.ruta = ruta; }
	public String getCuerpoPeticion() { return cuerpoPeticion; }
	public void setCuerpoPeticion(String c) { this.cuerpoPeticion = c; }
	public int getEstado() { return estado; }
	public void setEstado(int estado) { this.estado = estado; }
	public String getRespuesta() { return respuesta; }
	public void setRespuesta(String respuesta) { this.respuesta = respuesta; }
	public Instant getCaduca() { return caduca; }
	public void setCaduca(Instant caduca) { this.caduca = caduca; }
	public Instant getUsada() { return usada; }
	public void setUsada(Instant usada) { this.usada = usada; }
}
