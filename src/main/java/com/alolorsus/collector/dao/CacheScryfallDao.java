package com.alolorsus.collector.dao;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alolorsus.collector.entity.CacheScryfall;

@Repository
public interface CacheScryfallDao extends JpaRepository<CacheScryfall, String> {

	/** Las que se han usado hace poco y caducan pronto: se refrescan antes de que caduquen. */
	@Query("select c from cache_scryfall c where c.usada >= ?1 and c.caduca <= ?2 order by c.usada desc")
	List<CacheScryfall> porRefrescar(Instant usadaDesde, Instant caducaAntes, Pageable p);

	@Modifying
	@Transactional("albumTransactionManager")
	@Query("delete from cache_scryfall c where c.usada < ?1")
	int olvidarSinUso(Instant antes);

	@Modifying
	@Transactional("albumTransactionManager")
	@Query("update cache_scryfall c set c.usada = ?2 where c.clave = ?1")
	void marcarUso(String clave, Instant cuando);
}
