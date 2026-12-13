package com.alolorsus.collector.imp;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.alolorsus.collector.dao.AlbumDao;
import com.alolorsus.collector.dao.CartaDao;
import com.alolorsus.collector.entity.Album;
import com.alolorsus.collector.entity.Carta;
import com.alolorsus.collector.entity.Juego;
import com.alolorsus.collector.entity.Usuario;
import com.alolorsus.collector.service.AlbumService;

@Service
public class AlbumServiceImp implements AlbumService {

	private final int albumsPorPagina = 9;
	private final int cartasPorPagina = 9;

	@Autowired
	private AlbumDao albumDao;

	@Autowired
	private CartaDao cartaDao;

	@Override
	public Page<Album> getAlbumsFromUser(Usuario usuario, Integer pagina) {
		if (pagina == null)
			pagina = 0;
		Pageable pag = PageRequest.of(pagina, albumsPorPagina);
		return albumDao.findByUsuario(usuario, pag);
	}

	@Override
	public Page<Carta> getCartasFromAlbum(Album album, Integer pagina, Integer size) {
		if (pagina == null)
			pagina = 0;
		if (size == null)
			size = cartasPorPagina;
		Pageable pag = PageRequest.of(Math.max(0, pagina), Math.max(1, Math.min(size, 100)));
		return cartaDao.findByAlbum(album, pag);
	}

	@Override
	public Album crearAlbum(String nombre, Usuario usuario) {
		Album album = new Album();
		album.setNombre(nombre);
		album.setUsuario(usuario);
		album.setJuego(Juego.Magic);
		return albumDao.save(album);
	}

	@Override
	public Carta agregarCarta(String scryfallId, Integer album_id) {
		Carta carta = new Carta();
		carta.setScryfallId(scryfallId);
		Album album = albumDao.findById(album_id).orElse(null);
		if (album != null) {
			carta.setAlbum(album);
			System.out.println("casi");
		}
		return cartaDao.save(carta);
	}

	@Override
	public Album getAlbum(Integer album_id) {
		return albumDao.findById(album_id).orElse(null);
	}

	@Override
	public void eliminarCarta(Integer carta_id) {
		cartaDao.deleteById(carta_id);
	}

	@Override
	@org.springframework.transaction.annotation.Transactional
	public void eliminarAlbum(Integer album_id) {
		Album album = albumDao.findById(album_id).orElse(null);
		if (album == null) return;
		cartaDao.deleteAll(cartaDao.findAllByAlbum(album));
		albumDao.delete(album);
	}

	@Override
	public int countAlbumsFromUser(Usuario usuario) {
		return albumDao.countAlbumsByUsuario(usuario);
	}

	@Override
	public List<Album> getAllAlbumsFromUser(Usuario usuario) {
		return albumDao.findByUsuario(usuario);
	}

	@Override
	public Album editarAlbum(Album album, String nombre) {
		album.setNombre(nombre);
		return albumDao.save(album);
	}

	@Override
	public Carta getCarta(Integer id) {
		return cartaDao.findById(id).orElse(null);
	}

}
