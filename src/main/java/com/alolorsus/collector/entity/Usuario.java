package com.alolorsus.collector.entity;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.NotEmpty;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;


@Entity(name = "usuarios")
public class Usuario implements Serializable {

	@Id
	private String username;

	@NotEmpty
	@JsonIgnore
	private String password;

	@NotEmpty
	private String nombre;

	@NotEmpty
	private String email;

	@Temporal(TemporalType.DATE)
	private Date createAt;

	@OneToMany(mappedBy = "usuario")
	@JsonBackReference
	private List<Album> albumes;
	
	private String rol;

	/** Carta elegida como avatar: id de Scryfall. */
	@Column(length = 40)
	private String avatar;

	/** Preferencias de la interfaz en JSON (orden de estantes, densidad, idioma de búsqueda…). */
	@Column(length = 4000)
	private String preferencias;

	/** Cuenta de Google enlazada («sub» del token de Google). */
	@JsonIgnore
	@Column(length = 64, unique = true)
	private String googleId;

	/** true si la cuenta se creó con Google y aún no tiene contraseña propia. */
	@JsonIgnore
	private Boolean sinClave;

	public String getGoogleId() { return googleId; }
	public void setGoogleId(String googleId) { this.googleId = googleId; }
	public Boolean getSinClave() { return sinClave; }
	public void setSinClave(Boolean sinClave) { this.sinClave = sinClave; }
	/** Para el front: si hay que pedir la contraseña actual al cambiarla. */
	public boolean isTieneClave() { return !Boolean.TRUE.equals(sinClave); }
	public boolean isConGoogle() { return googleId != null; }

	public String getAvatar() { return avatar; }
	public void setAvatar(String avatar) { this.avatar = avatar; }
	public String getPreferencias() { return preferencias; }
	public void setPreferencias(String preferencias) { this.preferencias = preferencias; }
	
	
	// Getters y Setters

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public List<Album> getAlbumes() {
		return albumes;
	}

	public void setAlbumes(List<Album> albumes) {
		this.albumes = albumes;
	}

	public Date getCreateAt() {
		return createAt;
	}

	public void setCreateAt(Date createAt) {
		this.createAt = createAt;
	}

	public String getRol() {
		return rol;
	}

	public void setRol(String rol) {
		this.rol = rol;
	}

	private static final long serialVersionUID = 1L;

}
