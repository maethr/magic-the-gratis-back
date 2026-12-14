package com.alolorsus.collector.entity;

import java.io.Serializable;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.validation.constraints.NotEmpty;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

@Entity(name = "albums")
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")
public class Album implements Serializable {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Integer id;

	@NotEmpty
	private String nombre;

	@Enumerated(EnumType.STRING)
	private Juego juego;

	@OneToMany(mappedBy = "album")
	@JsonBackReference
	private List<Carta> cartas;

	@ManyToOne
	@com.fasterxml.jackson.annotation.JsonIgnore
	private Usuario usuario;

	/** album, deseos o mazo */
	private String tipo;
	/** Solo mazos: standard, pioneer, modern, legacy, vintage, pauper, commander, brawl, limitado, libre */
	private String formato;
	/** scryfallId de la carta de portada */
	private String portada;
	@jakarta.persistence.Column(length = 600)
	private String descripcion;
	private Boolean publico;
	/** Álbum de cartas para cambiar: se comparte como lista de cambios. */
	private Boolean cambio;
	/** Identificador público para compartir por enlace */
	@jakarta.persistence.Column(unique = true)
	private String enlace;

	public String getTipo() { return tipo == null ? "album" : tipo; }
	public void setTipo(String tipo) { this.tipo = tipo; }
	public String getFormato() { return formato; }
	public void setFormato(String formato) { this.formato = formato; }
	public String getPortada() { return portada; }
	public void setPortada(String portada) { this.portada = portada; }
	public String getDescripcion() { return descripcion; }
	public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
	public boolean isCambio() { return Boolean.TRUE.equals(cambio); }
	public void setCambio(Boolean cambio) { this.cambio = cambio; }
	public boolean isPublico() { return Boolean.TRUE.equals(publico); }
	public void setPublico(Boolean publico) { this.publico = publico; }
	public String getEnlace() { return enlace; }
	public void setEnlace(String enlace) { this.enlace = enlace; }

	/** Número total de copias del álbum. */
	public int getNumCartas() {
		return cartas == null ? 0 : cartas.stream().mapToInt(Carta::getCantidad).sum();
	}

	// Getters y Setters

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}

	public Integer getId() {
		return id;
	}

	public void setId(Integer id) {
		this.id = id;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public Juego getJuego() {
		return juego;
	}

	public void setJuego(Juego juego) {
		this.juego = juego;
	}

	public List<Carta> getCartas() {
		return cartas;
	}

	public static long getSerialversionuid() {
		return serialVersionUID;
	}



	private static final long serialVersionUID = 1L;

}
