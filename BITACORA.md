# Bitácora del reto DD-FS-20261211-libz

## Las tres horas

| Hito | Hora |
|---|---|
| **Inicio** (apertura del enunciado) | **08:45** |
| **Cierre de CRED-201** | **09:52** |
| **Fin** | **10:05** |

Duración total: 1 h 20 min, de los 120 minutos disponibles.

## Registro

| Hora | Evento |
|---|---|
| 08:45 | Inicio. Lectura del enunciado |
| 08:45–09:10 | Análisis, plan y decisiones iniciales (`docs/ANALISIS.md`, `docs/PLAN.md`, ADR-004 a ADR-016). Se decide recortar CRED-202 (solo back-end) y no usar caché |
| 09:15 | Plan confirmado. T-01: esqueleto, configuración del Anexo A y manejo de errores |
| 09:28 | T-02: dominio de la simulación; el ejemplo del Anexo C da 724.042 exacto |
| 09:34 | T-03: tablas, semilla del Anexo B y adaptadores R2DBC |
| 09:47 | T-04 y T-05: `POST /solicitudes` de punta a punta y seguridad JWT |
| 09:50 | CRED-203: `POSTMORTEM.md`, `MATRIZ-RIESGOS.md`, `COMO-EXTENDER.md` |
| **09:52** | **CRED-201 cerrado**: T-06 `GET /solicitudes/{id}` aislado por agencia (404 idéntico para otra agencia, inexistente y mal formado), enmascarado y con estado calculado; verificado con curl |
| 09:55 | Medición de rendimiento: POST p95 50,1 ms y GET p95 20,0 ms a ~8/s |
| 09:56–10:00 | 91 pruebas en verde (los 4 escenarios Gherkin incluidos); ADR en `docs/adr/`; README |
| 10:02 | Revisión contra los criterios: sin bloqueantes. Se corrigen tres hallazgos menores (`toString` sin datos personales, consecutivo sin clave generada, aviso en la guía de extensión) |
| **10:05** | **Fin**: verificación final, 91 pruebas en verde con `--rerun-tasks`, árbol de trabajo limpio |

## Lo que faltó y cómo lo haría

| Faltó | Por qué | Cómo lo haría |
|---|---|---|
| **CRED-202, la pantalla** | Recortada por prioridad (CRED-201 → CRED-203 → CRED-202) | Una página HTML + JS servida por la misma API. Datos y token solo en memoria; «Nueva atención» y 5 min de inactividad limpian el formulario y las variables; montos aceptados con `$` y puntos; errores del 400 junto al campo con `aria-describedby`; revisión con `@axe-core/cli`. Detalle en ADR-013 |
| Revisión automática de accesibilidad | No hay pantalla que revisar | `npx @axe-core/cli` sobre la página de CRED-202, como compuerta en CI |
| Prueba automática de la cadena real 401/403 | Las pruebas son unitarias (ADR-001); se verificó con curl | `WebTestClient` con `SecurityWebFilterChain` y `mockJwt()`, o `@SpringBootTest` contra `app_test` |
| Integración contra MySQL (SQL, Flyway, rollback, consecutivos concurrentes) | Tiempo; cubierto con curl y con la carga (480 POST sin un 409 ni 5xx) | Testcontainers o la BD `app_test` con Flyway en el ciclo de pruebas |
| Prueba de los `toString` enmascarados | Corrección hecha al final | Tres pruebas: documento, contacto y `AsociadoRequest` no contienen los valores completos |
| 401/403 de la cadena con cuerpo `ProblemDetail` | Hoy salen sin cuerpo; no es parte del contrato | `ServerAuthenticationEntryPoint` y `ServerAccessDeniedHandler` que escriban `ProblemDetail` |
| Medición en un ambiente parecido a producción | Solo había un portátil | Preproducción con 4 instancias y el generador en otra máquina |
