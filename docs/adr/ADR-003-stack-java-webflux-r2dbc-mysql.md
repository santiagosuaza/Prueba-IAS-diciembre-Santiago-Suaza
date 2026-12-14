# ADR-003: Java 21 con Spring WebFlux, R2DBC y MySQL 8.4; Flyway por JDBC

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: stack · rendimiento

## Problema
"Tecnología libre". RNF: POST p95 < 300 ms sostenido a 8 radicaciones/s y GET p95 < 150 ms, con 310 analistas concurrentes en el pico. Base de datos local o embebida.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Spring Boot 4 + WebFlux + R2DBC + MySQL 8.4 (Docker), Flyway por JDBC solo al arrancar | Pocos hilos atienden muchas conexiones; el proyecto base del equipo ya es reactivo; MySQL es el motor real de la cooperativa | Curva de Reactor; Flyway no soporta R2DBC y requiere el driver JDBC aparte |
| 2. Spring MVC + JPA | Más simple y conocido | Un hilo por petición; JPA trae carga perezosa y `ddl-auto` que no hacen falta |
| 3. H2 embebida | Cero infraestructura | Dialecto distinto al de producción; esconde errores de SQL |

## Decisión
Opción 1. Controllers anotados que devuelven `Mono`; puertos de dominio que devuelven `Mono` (única dependencia de Reactor en el dominio); `@Transactional` en los casos de uso; regla dura: nada bloqueante en la cadena (`block`, `subscribe` manual, JDBC, `Thread.sleep`).

## Qué acepto a cambio
Depuración más difícil y errores como señales. Requiere Docker con `pt-mysql` para ejecutar la app (no para las pruebas).

## Evidencia
`prueba/build.gradle`, `application.yml`; medición: POST p95 50,1 ms y GET p95 20,0 ms (`docs/evidencia/`).
