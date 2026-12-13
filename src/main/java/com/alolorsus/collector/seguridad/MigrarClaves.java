package com.alolorsus.collector.seguridad;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.alolorsus.collector.dao.UsuarioDao;
import com.alolorsus.collector.entity.Usuario;

/** Al arrancar, envuelve en BCrypt cualquier contraseña que siga en MD5. */
@Component
public class MigrarClaves implements ApplicationRunner {

	private final UsuarioDao usuarios;

	public MigrarClaves(UsuarioDao usuarios) {
		this.usuarios = usuarios;
	}

	@Override
	public void run(ApplicationArguments args) {
		int n = 0;
		for (Usuario u : usuarios.findAll()) {
			if (u.getPassword() != null && !Claves.esBcrypt(u.getPassword())) {
				u.setPassword(Claves.cifrarMd5(u.getPassword().toLowerCase()));
				usuarios.save(u);
				n++;
			}
		}
		if (n > 0) System.out.println("Contraseñas migradas a BCrypt: " + n);
	}
}
