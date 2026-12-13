package com.alolorsus.collector.dao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import com.alolorsus.collector.entity.Usuario;

@Repository
public interface UsuarioDao extends CrudRepository<Usuario, String>{

	@Query("select u from usuarios u where u.username = ?1 and u.password = ?2")
	public Usuario findByUsernameAndPassword(String username, String password);

	public Usuario findByGoogleId(String googleId);

	public Usuario findFirstByEmailIgnoreCase(String email);

	@Query("select u from usuarios u")
	public Page<Usuario> findAll(Pageable pageable);
	
}
