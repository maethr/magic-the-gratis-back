package com.alolorsus.collector.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.alolorsus.collector.entity.Album;
import com.alolorsus.collector.entity.Carta;

@Repository
public interface CartaDao extends JpaRepository<Carta, Integer>{
	
	@Query("select c from cartas c where c.album = ?1 order by c.id")
	public java.util.List<Carta> findAllByAlbum(Album album);

	@Query("select c from cartas c where c.album.usuario.username = ?1 order by c.id")
	public java.util.List<Carta> findAllByUsuario(String username);

	@Query("select c from cartas c where c.album = ?1 and c.scryfallId = ?2")
	public java.util.List<Carta> findCopias(Album album, String scryfallId);

	@Query("select c from cartas c where c.album = ?1 order by c.id")
	public Page<Carta> findByAlbum(Album album, Pageable pagina);
	
}
