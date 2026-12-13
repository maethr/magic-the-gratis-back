package com.alolorsus.collector.dao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.alolorsus.collector.entity.PrecioDia;

@Repository
public interface PrecioDiaDao extends JpaRepository<PrecioDia, Long> {

	boolean existsByFecha(LocalDate fecha);

	@Query("select p.scryfallId from precios p where p.fecha = ?1")
	List<String> idsDelDia(LocalDate fecha);

	@Query("select p from precios p where p.scryfallId in ?1 and p.fecha >= ?2 order by p.fecha")
	List<PrecioDia> desde(Collection<String> ids, LocalDate desde);

	@Query("select p from precios p where p.scryfallId = ?1 and p.fecha >= ?2 order by p.fecha")
	List<PrecioDia> deCarta(String id, LocalDate desde);

	@Query("select distinct c.scryfallId from cartas c")
	List<String> idsGuardados();
}
