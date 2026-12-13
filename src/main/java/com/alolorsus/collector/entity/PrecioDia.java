package com.alolorsus.collector.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Precio de una impresión en Cardmarket (vía Scryfall) en un día. Lo escribe solo el servidor,
 * cada mañana, para las cartas que alguien tiene guardadas: Scryfall solo da el precio de hoy
 * y así se puede ver cómo cambia.
 */
@Entity(name = "precios")
@Table(name = "precios", uniqueConstraints = @UniqueConstraint(columnNames = { "scryfallId", "fecha" }),
		indexes = @Index(columnList = "fecha"))
public class PrecioDia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(name = "scryfallId", length = 36, nullable = false)
	private String scryfallId;
	@Column(nullable = false)
	private LocalDate fecha;
	private Double eur;
	private Double eurFoil;
	private Double eurEtched;

	public PrecioDia() { }

	public PrecioDia(String scryfallId, LocalDate fecha, Double eur, Double eurFoil, Double eurEtched) {
		this.scryfallId = scryfallId; this.fecha = fecha; this.eur = eur; this.eurFoil = eurFoil; this.eurEtched = eurEtched;
	}

	public Long getId() { return id; }
	public String getScryfallId() { return scryfallId; }
	public LocalDate getFecha() { return fecha; }
	public Double getEur() { return eur; }
	public Double getEurFoil() { return eurFoil; }
	public Double getEurEtched() { return eurEtched; }

	/** Precio según el acabado de la copia, como en la web. */
	public Double segun(String acabado) {
		if ("foil".equals(acabado)) return eurFoil;
		if ("etched".equals(acabado)) return eurEtched != null ? eurEtched : eurFoil;
		return eur;
	}
}
