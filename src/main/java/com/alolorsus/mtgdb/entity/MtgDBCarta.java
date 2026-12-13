package com.alolorsus.mtgdb.entity;

import java.io.Serializable;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;


@Entity(name = "cards")
public class MtgDBCarta implements Serializable {

	@Id
	private Integer id;
	
	private String name;
	
	private String manaCost;
	
	private Float convertedManaCost;
	
	private String colors;
	
	private String text;
	
	@Enumerated(EnumType.STRING)
	private Rareza rarity;
	
	private String scryfallId;
	private String scryfallIllustrationId;
	private String scryfallOracleId;
	
	private String setCode;

	
	// Getters & Setters

	public Integer getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getManaCost() {
		return manaCost;
	}

	public Float getConvertedManaCost() {
		return convertedManaCost;
	}

	public String getColors() {
		return colors;
	}

	public Rareza getRarity() {
		return rarity;
	}

	public String getScryfallId() {
		return scryfallId;
	}

	public String getScryfallIllustrationId() {
		return scryfallIllustrationId;
	}

	public String getScryfallOracleId() {
		return scryfallOracleId;
	}

	public String getSetCode() {
		return setCode;
	}

	public void setSetCode(String setCode) {
		this.setCode = setCode;
	}
	
	public String getText() {
		return text;
	}

	public void setText(String text) {
		this.text = text;
	}



	private static final long serialVersionUID = 1L;

}
