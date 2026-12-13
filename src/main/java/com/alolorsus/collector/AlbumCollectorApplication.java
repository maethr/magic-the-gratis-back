package com.alolorsus.collector;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@SpringBootApplication
@EnableAutoConfiguration(exclude = { DataSourceAutoConfiguration.class })
@Configuration
@ComponentScan(basePackages = { "com.alolorsus.mtgdb", "com.alolorsus.collector" })
public class AlbumCollectorApplication {

	public static void main(String[] args) {
		SpringApplication.run(AlbumCollectorApplication.class, args);
	}

	// Sin CORS: el front se sirve desde el mismo origen y reenvía /collector al back.
	// Las peticiones que cambian datos solo se aceptan desde la propia web (seguridad/Escudo).

}
