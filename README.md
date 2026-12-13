## Magic the Gratis · Back-end

Back-end de Album Collector en **Spring Boot 4.2** con **Java 25** y MariaDB.

### Requisitos

- JDK 25.
- MariaDB (o MySQL) con dos bases de datos:
  - `collector`: usuarios, álbumes y cartas guardadas. Las tablas se crean solas al arrancar.
  - `mtgjson`: catálogo de cartas, solo lectura. Es la tabla `cards` de [MTGJSON](https://mtgjson.com/) (`AllPrintings.sql`) con estas columnas: `id`, `name`, `manaCost`, `convertedManaCost`, `colors`, `text`, `rarity`, `scryfallId`, `scryfallIllustrationId`, `scryfallOracleId`, `setCode`. En el MTGJSON actual los identificadores de Scryfall están en `cardIdentifiers` y `convertedManaCost` se llama `manaValue`, así que hay que construir la tabla con un `JOIN` entre `cards` y `cardIdentifiers` por `uuid`.

### Configuración

Por variables de entorno (con valores por defecto en `application.properties`):

| Variable | Por defecto |
|---|---|
| `MAGIC_DB_URL` | `jdbc:mariadb://localhost:3306` |
| `MAGIC_DB_USER` | `admin` |
| `MAGIC_DB_PASSWORD` | `admin` |
| `MAGIC_BACK_PORT` | `8080` |

### Arrancar

```
./mvnw spring-boot:run
```

O compilar y lanzar el jar:

```
./mvnw -DskipTests package
java -jar target/AlbumCollector-0.0.1-SNAPSHOT.jar
```

### Notas de la actualización (2026)

- Spring Boot 2.4 → 4.2, Java 16 → 25, `javax.*` → `jakarta.*`.
- Conector de MySQL cambiado por el de MariaDB; el dialecto de Hibernate se detecta solo.
- Consultas JPQL ajustadas para Hibernate 7 (comparar entidades con `=` y no con `like`).
- Quitadas las dependencias de OAuth2/JWT, que no se usaban.
- Las peticiones a Scryfall llevan `User-Agent` y `Accept`, que Scryfall exige.

## Copyright

Copyright 2021, Miguel Bautista Pérez y Alonso Viñé Barrancos

Todos los derechos reservados
