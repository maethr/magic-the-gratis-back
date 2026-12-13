package com.alolorsus.mtgdb.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import com.alolorsus.mtgdb.entity.MtgDBCarta;

public interface MtgDBDao extends CrudRepository<MtgDBCarta, Integer>{

	@Query("select c from cards c where c.scryfallId like ?1 group by c.scryfallId")
	public MtgDBCarta findByScryfallId(String scryfallId);
	
	///// Buscador
	
	@Query("select c from cards c where c.name like %?1% group by c.scryfallOracleId")
	public Page<MtgDBCarta> findByNameGroupByOracle (String nombre, Pageable pagina);
	
	@Query("select c from cards c where c.name like %?1% group by c.scryfallIllustrationId")
	public Page<MtgDBCarta> findByNameGroupByIllustration (String nombre, Pageable pagina);
	
	@Query("select c from cards c where c.name like %?1% group by c.scryfallId")
	public Page<MtgDBCarta> findByNameGroupById (String nombre, Pageable pagina);
	
	@Query("select c from cards c where c.scryfallOracleId like ?1 group by c.scryfallIllustrationId")
	public Page<MtgDBCarta> findByOracleGroupByIllustration (String scryfallOracleId, Pageable pagina);
	
	@Query("select c from cards c where c.scryfallIllustrationId like ?1 group by c.scryfallId")
	public Page<MtgDBCarta> findByIllustrationGroupById (String scryfallIllustrationId, Pageable pagina);
	
	////// Buscador set
	
	@Query("select c from cards c where c.name like %?1% and c.setCode like ?2 group by c.scryfallOracleId")
	public Page<MtgDBCarta> findByNameAndSetGroupByOracle (String nombre, String setCode, Pageable pagina);
	
	@Query("select c from cards c where c.name like %?1% and c.setCode like ?2 group by c.scryfallIllustrationId")
	public Page<MtgDBCarta> findByNameAndSetGroupByIllustration (String nombre, String setCode, Pageable pagina);
	
	@Query("select c from cards c where c.name like %?1% and c.setCode like ?2 group by c.scryfallId")
	public Page<MtgDBCarta> findByNameAndSetGroupById (String nombre, String setCode, Pageable pagina);
}
