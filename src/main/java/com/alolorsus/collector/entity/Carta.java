package com.alolorsus.collector.entity;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotEmpty;

import com.fasterxml.jackson.annotation.JsonIdentityReference;
import com.fasterxml.jackson.annotation.JsonManagedReference;

@Entity(name = "cartas")
public class Carta implements Serializable {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Integer id;
	
	@NotEmpty
	@Column(name = "scryfallId")
	private String scryfallId;
	
	/** Copias iguales (misma impresión, acabado, estado, idioma y zona). */
	private Integer cantidad;
	/** normal, foil o etched */
	private String acabado;
	/** MT, NM, EX, GD, LP, PL, PO (escala de Cardmarket) */
	private String estado;
	/** Código de idioma de Scryfall: en, es, fr, de, it, pt, ja, ko, ru, zhs, zht */
	private String idioma;
	/** Solo en mazos: principal, banquillo, comandante, companero */
	private String zona;
	/** Nombre de la carta en inglés y oracle_id: permiten contar copias entre impresiones */
	private String nombre;
	private String oracleId;
	/** Nota corta de la persona sobre esta carta en su mazo («entra por Atraxa», «cambiar por foil»). */
	@Column(length = 140)
	private String nota;
	@jakarta.persistence.Temporal(jakarta.persistence.TemporalType.TIMESTAMP)
	private java.util.Date fechaAlta;

	@ManyToOne
	@JsonManagedReference
	@JsonIdentityReference(alwaysAsId = true)
	private Album album;
	
	
	// Getters y Setters
	
	private static final long serialVersionUID = 1L;

	public Integer getId() {
		return id;
	}

	public void setId(Integer id) {
		this.id = id;
	}

	public String getScryfallId() {
		return scryfallId;
	}

	public void setScryfallId(String scryfallId) {
		this.scryfallId = scryfallId;
	}

	public int getCantidad() { return cantidad == null || cantidad < 1 ? 1 : cantidad; }
	public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }
	public String getAcabado() { return acabado == null ? "normal" : acabado; }
	public void setAcabado(String acabado) { this.acabado = acabado; }
	public String getEstado() { return estado == null ? "NM" : estado; }
	public void setEstado(String estado) { this.estado = estado; }
	public String getIdioma() { return idioma == null ? "en" : idioma; }
	public void setIdioma(String idioma) { this.idioma = idioma; }
	public String getZona() { return zona == null ? "principal" : zona; }
	public void setZona(String zona) { this.zona = zona; }
	public String getNombre() { return nombre; }
	public void setNombre(String nombre) { this.nombre = nombre; }
	public String getOracleId() { return oracleId; }
	public void setOracleId(String oracleId) { this.oracleId = oracleId; }
	public java.util.Date getFechaAlta() { return fechaAlta; }
	public void setFechaAlta(java.util.Date fechaAlta) { this.fechaAlta = fechaAlta; }
	public Integer getAlbumId() { return album == null ? null : album.getId(); }

	public Album getAlbum() {
		return album;
	}

	public void setAlbum(Album album) {
		this.album = album;
	}

	public String getNota() { return nota; }
	public void setNota(String nota) { this.nota = nota; }
}
