# ADR-014: Verificación: qué se probó, qué no y por qué

Estado: aceptada
Fecha y hora: 2026-12-14 10:00
Etiquetas: pruebas · rendimiento

## Problema
"Verificación mínima: pruebas automatizadas con un solo comando, una medición de rendimiento del endpoint más exigido y una revisión automática de accesibilidad. En un ADR indica qué probaste, qué no y por qué."

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Unitarias por capa (ADR-001) + script Node sin dependencias para la carga + curl manual de 401/403/404 | Todo corre en el equipo tal como está | Las unitarias no cubren SQL ni la cadena de seguridad real |
| 2. k6 en Docker | Herramienta estándar de carga | No hay acceso a la imagen `grafana/k6` en el equipo |
| 3. JMeter o Gatling | Reportes ricos | No instalados; pesados de preparar en el tiempo |
| 4. Testcontainers + `@SpringBootTest` | Más cobertura | Tiempo y Docker en cada prueba |

## Decisión
Opción 1. Se verificó en el equipo que no hay herramienta de carga instalada (k6, hey, ab, jmeter, oha, wrk) y que sí hay Node 23.

| Qué | Cómo | Resultado |
|---|---|---|
| Pruebas automáticas | `cd prueba; .\gradlew.bat test` | **139 pruebas, 0 fallidas, 0 errores** (dominio, casos de uso, controllers, handler, adaptadores, seguridad); los 4 escenarios Gherkin incluidos. Eran 91 al entregar; las 48 restantes cubren `POST /auth/login` (ADR-018) |
| Rendimiento del POST (el más exigido) | `node carga/radicar-8rps.mjs`: llegada constante de 8/s durante 60 s; cada POST da de alta un asociado nuevo (el caso más costoso) | 480 peticiones, 100 % 201, **p50 26,8 ms · p95 50,1 ms** · p99 663,9 ms · máx 1.188,8 ms → **cumple** (< 300 ms) |
| Rendimiento del GET | Mismo script, `MODO=get`, 30 s | 240 peticiones, 100 % 200, **p95 20,0 ms** → **cumple** (< 150 ms) |
| 401 / 403 / 404 idéntico / 422 sin escrituras | curl con la app y MySQL arriba | Correctos (`docs/EVIDENCIA-PRUEBAS.md`) |
| Accesibilidad | — | **No probada**: no hay pantalla (ADR-013) |

## Qué acepto a cambio
- **No probado en automático:** SQL real, migraciones Flyway, cadena `SecurityWebFilterChain`, atomicidad de consecutivos bajo concurrencia y rollback de `@Transactional`. Se cubrieron con curl y con la carga (480 POST concurrentes sin un solo 409 ni 5xx).
- **Límites de la medición:** la tasa real fue 7,5/s y no 8/s (resolución del temporizador de Windows); el generador, la API y MySQL corren en el mismo portátil, sin la red de agencia; el p99 de 664 ms se concentra en los primeros segundos (calentamiento de la JVM). Una corrida en un ambiente de preproducción con 4 instancias es el siguiente paso.
- **Accesibilidad:** sin evidencia de WCAG 2.2 AA (R16).

## Evidencia
`docs/EVIDENCIA-PRUEBAS.md`, `docs/evidencia/rendimiento-post.txt`, `docs/evidencia/rendimiento-get.txt`, `carga/radicar-8rps.mjs`; commit `c9cae57`.
