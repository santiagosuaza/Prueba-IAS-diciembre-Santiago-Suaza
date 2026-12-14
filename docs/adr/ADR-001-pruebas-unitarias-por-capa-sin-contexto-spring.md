# ADR-001: Pruebas unitarias por capa, sin levantar Spring ni la base de datos

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: pruebas

## Problema
"Pruebas automatizadas con un solo comando" (Verificación mínima) en una ventana de 120 minutos. Las pruebas deben ser rápidas, deterministas y fáciles de defender en la sustentación.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Unitarias por capa: dominio puro; casos de uso con Mockito y `StepVerifier`; controllers con `WebTestClient.bindToController` + `GlobalExceptionHandler`; adaptadores con el repositorio simulado | Rápidas (segundos), sin Docker, verifican JSON, 400 y `ProblemDetail` | No ejercitan el SQL real, las migraciones ni la cadena de seguridad completa |
| 2. `@SpringBootTest` + Testcontainers con MySQL | Más fieles a producción | Lentas de escribir y de correr; dependen de Docker en cada ejecución |
| 3. Solo pruebas manuales con curl | Cero código de prueba | No repetibles; no cumplen "un solo comando" |

## Decisión
Opción 1. Nombres BDD en español (`dado_..._cuando_..._entonces_...`), `@ParameterizedTest` para bordes, prohibido `assertNotNull` como única aserción. Lo que no cubren (SQL, Flyway, cadena 401/403) se verificó a mano con `bootRun` + curl.

## Qué acepto a cambio
Riesgo R5 de `MATRIZ-RIESGOS.md`: un error de SQL o de la cadena de seguridad no lo detecta `gradlew test`. Siguiente paso: integración contra la BD `app_test`.

## Evidencia
`prueba/src/test/java/...`; `docs/EVIDENCIA-PRUEBAS.md` (conteo real de `.\gradlew.bat test`); commit `58fd43b`.
