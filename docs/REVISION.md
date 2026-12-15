# Revisión de código, segunda vuelta (20:45): cierre de hallazgos y T-09

## 1. Veredicto

**⚠️ Cumple con observaciones.** No hay bloqueantes ni mayores abiertos. `gradlew build` da `BUILD SUCCESSFUL`, con 300 pruebas, 0 fallos y 0 omitidas (suma de `build/test-results/test/*.xml`; en la primera vuelta eran 239). El Mayor M-1 está cerrado, y m-1 y m-3 también. Quedan dos Menores: m-2, aceptado por tiempo, y m-4, nuevo, sobre `System.out` en la medición T-09.

## 2. Estado de los hallazgos de la primera vuelta (commit e6793dc)

| Hallazgo | Estado | Evidencia |
|---|---|---|
| M-1 (Mayor). Pruebas del procesador de pagos y de `CambioPago` | ✅ Cerrado | `ProcesarPagosPendientesUseCaseTest` (13 `@Test`) cubre: 202 a enviado (`:90`); la misma referencia RE7103 en dos intentos (`:107`); banco no disponible, sin `guardar` y el lote completa (`:128`); `referencia_repetida` (`:142`); `datos_invalidos` a `pago_rechazado` (`:159`); asegurado inexistente (`:176`); en la conciliación, exitosa, rechazada por embargo, en proceso y lista vacía (`:190-241`); choque de versión sin cortar el lote (`:255`); error de negocio y error técnico en el primero de dos (`:286`, `:300`); y ningún pendiente (`:312`). `CambioPagoPorRespuestaDelBancoTest` tiene 8 pruebas y `TransferenciaTest:110` cubre `aplicarA` fuera de `pago_en_proceso` con `ConflictoException`. `DetalleReembolsoRestMapperTest:25-38` comprueba que operaciones no recibe el diagnóstico y que documento y cuenta llegan con `******4128` y `******9031`. También hay `DatosSensiblesToStringTest` (4), `BancoCordilleraSimuladoAdapterTest` (4) y `BancoCordilleraHttpAdapterContratoTest` (8). Todos los nombres siguen `dado_cuando_entonces`. |
| m-1 (Menor). `ORDER BY actualizado_en` sin índice | ✅ Cerrado | `ReembolsoR2dbcRepository.java:19` queda como `... WHERE estado = 'pago_en_proceso' ORDER BY id LIMIT :limite`, que coincide con `idx_reembolso_estado (estado, id)`. El comentario de `:16` está actualizado. El commit 0934f7e dice que se revisó con EXPLAIN en MySQL; esta revisión no lo repitió. |
| m-2 (Menor). Sin pruebas de `AseguradoPersistenceAdapter` ni `TarifaPersistenceAdapter` | ⚠️ Aceptado por escrito | No se hizo por falta de tiempo, por decisión del coordinador en esta vuelta. Riesgo bajo: los dos adaptadores solo delegan y mapean, y el SQL real (incluido `FOR UPDATE`) está fuera de las pruebas automáticas por ADR-001 y R7. Hay verificación manual en `docs/EVIDENCIA-PRUEBAS.md`. |
| m-3 (Menor). `ConflictoException` del procesador en ERROR | ✅ Cerrado | `ProcesarPagosPendientesUseCase.java:56-60` tiene `onErrorResume(NegocioException.class, …)` con `log.warn(... codigo=...)` antes del genérico en ERROR (`:61-62`). Lo cubre `ProcesarPagosPendientesUseCaseTest:286`. |

## 3. Revisión de lo nuevo: T-09 (commit ac38e54)

| Aspecto | Estado | Evidencia |
|---|---|---|
| Ubicación | ✅ | `src/test/java/com/ias/prueba/carga/MedicionRadicacion.java` (117 líneas) y `Resultado.java` (62 líneas) están en el classpath de test y no entran en el `bootJar`. |
| Tarea Gradle | ✅ | `build.gradle:42-48`: `medirRadicacion` es de tipo `JavaExec`, usa `sourceSets.test.runtimeClasspath` y `mainClass = 'com.ias.prueba.carga.MedicionRadicacion'`. No depende de `check`, así que no corre dentro de `build`; se ejecuta contra la app levantada con `--args`. |
| No interfiere con las pruebas | ✅ | Las clases no terminan en `*Test` ni tienen `@Test`, así que JUnit no las ejecuta. El build está en verde. |
| Salida por consola | ⚠️ m-4 | Ver el hallazgo m-4. |
| Evidencia | ✅ | `docs/evidencia/medicion-radicacion.txt` registra POST p95 68 ms (< 3000) y GET p95 28 ms (< 300), con 0 errores. |

## 4. Revisiones automáticas de esta vuelta

- **Build:** `BUILD SUCCESSFUL in 4s`. Resultados: `tests 300 skipped 0 fail 0`.
- **Pruebas:** `grep -rn "\.block()\|assertNotNull" src/test` sale vacío. La búsqueda de archivos con Mono o Flux que no usan StepVerifier ni WebTestClient también sale vacía.
- **Tamaño de clases:** la más grande es `Reembolso.java` con 96 líneas, seguida de `RadicarReembolsoUseCase.java` (92) y `ProcesarPagosPendientesUseCase.java` (87).
- **`System.out|System.err|printStackTrace` en `src`:** solo aparece en `src/test/java/com/ias/prueba/carga/` (ver m-4). En `src/main` no hay ninguno.

## 5. Hallazgos abiertos

### Bloqueantes
Ninguno.

### Mayores
Ninguno.

### Menores

**m-2. Las clases `@Repository` del asegurado y de la tarifa no tienen pruebas de adaptador.** Aceptado por escrito por falta de tiempo; ver la sección 2.
- **Responsable si se retoma:** `tester`. La corrección sería una prueba con Mockito del `R2dbcRepository` por adaptador.

**m-4. `System.out` en la herramienta de medición T-09.**
- **Criterio:** §11 y la revisión automática "Logs y salidas indebidas" (`grep System.out src`).
- **Evidencia:** `MedicionRadicacion.java:46,52,58` y `Resultado.java:43-50` usan `System.out.println` y `printf`.
- **Por qué es solo Menor:** es una utilidad de consola que corre fuera del servicio, en el classpath de test. Su salida es el informe que se guarda en `docs/evidencia/`. No registra datos sensibles: imprime fecha, URL, tasas y latencias.
- **Corrección:** cualquiera de las dos.
  - Opción 1: dejarlo así y registrar la excepción en DECISIONES (la herramienta escribe su reporte por stdout).
  - Opción 2: usar un `Logger` SLF4J con un patrón sin prefijo.
- **Responsable:** `desarrollador`.

## 6. Lo que no se pudo verificar

- **EXPLAIN de la nueva consulta de pendientes:** no se repitió. Se toma la afirmación del commit 0934f7e de que, en `app_t06`, la consulta usa el índice sin filesort.
- **Medición T-09:** no se volvió a correr la medición (necesita la app y MySQL levantados). Se revisó el código y la evidencia escrita.
- **Escaneo de vulnerabilidades (OWASP):** sigue sin correrse, como se registró en R12.
- **SQL real, `FOR UPDATE` y Flyway contra MySQL:** siguen fuera de las pruebas automáticas por ADR-001 y R7.

---

# Anexo: primera vuelta (20:31, commit e6793dc)


## 1. Veredicto

**⚠️ Cumple con observaciones.** No hay bloqueantes. `gradlew build` está en verde, con 239 pruebas, 0 fallos y 0 omitidas. Todas las revisiones automáticas salen limpias. Los requisitos críticos del enunciado están implementados y tienen evidencia en el código: pago una sola vez, deducible con `FOR UPDATE`, CUFE normalizado con índice usable, datos sensibles protegidos y acceso por rol. Queda una observación Mayor sobre la cobertura de pruebas de T-07, que está en curso por el tester, y tres Menores.

## 2. Tabla por sección de CRITERIOS-REVISION.md

| Sección | Estado | Evidencia |
|---|---|---|
| 1. Arquitectura | ✅ | La búsqueda de imports de frameworks en `/domain/` sale vacía. `import reactor` en el dominio fuera de `gateways/` también sale vacío. Los casos de uso no importan `data`, `r2dbc`, `http` ni `entrypoints.web` (salida vacía). `@Table` y `ReactiveCrudRepository` aparecen solo en `drivenadapters` (salida vacía). El árbol `domain/model/<agregado>/gateways`, `application/usecase/<agregado>` e `infrastructure/{entrypoints,drivenadapters,config,security}` sigue la estructura obligatoria. |
| 2. Controllers | ✅ | `ReembolsoController.java:45-76`: delgado, usa `@Valid @RequestBody`, pasa por el mapper y el caso de uso, y devuelve `Mono<ResponseEntity<XxxResponse>>`. El único `?:` (`:80`) elige entre 201 y 200, una decisión HTTP y no de negocio. Los DTO de entrada tienen `@JsonIgnoreProperties` (la búsqueda con `grep -L` sale vacía). No hay `MethodArgumentNotValidException` (salida vacía). La validación llega por `WebExchangeBindException` y `HandlerMethodValidationException` (`TecnicoExceptionHandler.java:29-38`, ADR-022). |
| 3. Casos de uso | ✅ | Una clase por caso de uso, cada una con un solo `ejecutar`. Los pasos tienen nombre de negocio: `RadicarReembolsoUseCase.java:59-91` tiene `radicarUnaVez`, `radicarFacturaNueva`, `tarifaDe` y `decidirYGuardar`. `@Transactional` está en Radicar (`:48`) y en Resolver (`ResolverRevisionUseCase.java:33`), y `readOnly` en Consultar (`ConsultarReembolsoUseCase.java:24`). `ProcesarPagosPendientesUseCase` no lleva transacción a propósito (ADR-023.2). Inyección por constructor: la búsqueda de `@Autowired` sale vacía. |
| 4. Dominio | ✅ | Las reglas RN viven en el modelo: `Usuario.exigirAseguradoPropio/exigirAuditor/exigirPuedeConsultar/puedeVerDiagnostico` (`Usuario.java:32-55`), `Reembolso.confirmarReenvio/resolverRevision/referenciaCliente` (`Reembolso.java:53-90`), `Asegurado.liquidar` (`Asegurado.java:53`) y las reglas como Strategy en `domain/model/reembolso/reglas`. No hay setters públicos (`grep "public void set"` sale vacío). Son records inmutables con `requireNonNull`. |
| 5. Persistencia | ✅ con observación | `FOR UPDATE` en `AseguradoR2dbcRepository.java:12`. `UNIQUE(cufe)` más `CHECK(cufe = LOWER(cufe))` en `V1__crear_tablas.sql`, y la búsqueda es por igualdad (`findByCufe`). `UNIQUE(asegurado, idempotency_key)`. `@Version` en `reembolso.version`. El adaptador traduce la carrera de CUFE a RN-01 (`ReembolsoPersistenceAdapter.java:64-71`). Ver el hallazgo M-2 sobre `ORDER BY actualizado_en`. |
| 6. DTOs y mapeos | ✅ | `dto/in` y `dto/out` son records separados. Los mappers son manuales y estáticos (`ReembolsoRestMapper`, `DetalleReembolsoRestMapper`, `ReembolsoPersistenceMapper`, `BancoCordilleraMapper`). La visibilidad la decide el dominio: `detalle.verDiagnostico()` y `reembolso.requierePago()` en `DetalleReembolsoRestMapper.java:78,94`. |
| 7. Errores | ✅ | La jerarquía en `domain/exception` es `NegocioException`, de la que salen NoEncontrado, ReglaNegocio, Conflicto, FacturaRepetida, NoAutenticado y AccesoDenegado. Estados HTTP: 404, 422, 409, 401 y 403 (`NegocioExceptionHandler.java:29-60`), 400, 409 de concurrencia y 500 "Error interno" (`TecnicoExceptionHandler.java:29-69`). `include-stacktrace: never` e `include-message: never` (`application.yml:18-21`). Los logs usan WARN para negocio y validación (solo código o nombres de campo) y ERROR para lo inesperado. |
| 8. Null-safety | ✅ | La búsqueda de `.get()` solo encuentra `webClient.get()` (`BancoCordilleraHttpAdapter.java:48`), que es el verbo HTTP y no `Optional.get()`. No hay `get(0)`, `Mono.just(null)` ni `return null`. Se usan `Mono.justOrEmpty` (`RadicarReembolsoUseCase.java:85`, `ProcesarPagosPendientesUseCase.java:77`) y `orElseThrow` (`Reembolso.java:94,99`). |
| 9. Calidad | ✅ | La clase más grande tiene 96 líneas (`Reembolso.java`). Ninguna pasa de 10 métodos (`Reembolso` llega a 10 justo, ADR-022 y ADR-023). Ningún método pasa de 30 líneas ni de complejidad 6 en lo revisado. |
| 10. Pruebas | ⚠️ | Hay 239 pruebas en verde. No hay `@SpringBootTest`, `.block()` en pruebas ni `assertNotNull` (salidas vacías). Todo archivo con Mono/Flux usa StepVerifier o WebTestClient (salida vacía). Todos los métodos `@Test` siguen el patrón `dado_cuando_entonces`; los únicos que no lo siguen son de soporte (`configurar`, `assertProblema`…). Ver M-1 sobre la cobertura de T-07. |
| 11. Seguridad | ✅ | Los únicos secretos son `${DB_PASSWORD:app}` (`application.yml:9,26`), un valor por defecto local ya registrado en R13. `.env` está en `.gitignore:1` y hay `.env.example`. No hay `System.out` ni `printStackTrace` (salida vacía). `toString` enmascarado en `Diagnostico`, `Documento`, `Cuenta`, `Asegurado`, `Transferencia` y `Reembolso`. `log-request-details: false` (`application.yml:14-16`). No se incluye `spring-boot-starter-security` (la autenticación es simulada por `X-Usuario`, ADR-004 y R2). |
| 12. Build | ✅ | `BUILD SUCCESSFUL in 23s`, con 239 pruebas, 0 fallos y 0 errores. Boot 4.2.0 es estable, con toolchain Java 21 y solo `mavenCentral()`. La única versión fijada a mano es springdoc 3.3.0, que es la excepción permitida. `0.0.1-SNAPSHOT` es la versión del proyecto, no del framework. Dependencias: actuator se usa (`management.endpoints...include: health,info`). flyway, spring-jdbc y mysql-connector se usan para las migraciones por JDBC. validation se usa por los `@Valid`. springdoc se usa por autoconfiguración. Ninguna sobra. |

### Requisitos críticos del enunciado

| Requisito | Estado | Evidencia |
|---|---|---|
| Referencia fija ante el banco | ✅ | `Reembolso.referenciaCliente()` devuelve "RE" + id (`Reembolso.java:98-100`). El POST envía `Idempotency-Key = referencia` (`BancoCordilleraHttpAdapter.java:38`). Una respuesta 422 `referencia_repetida` cuenta como enviada y se concilia (ADR-023). |
| Idempotencia de la app persistida | ✅ | Hay `UNIQUE(asegurado, idempotency_key)` en V1 y `buscarPorIdempotencia` se ejecuta bajo el lock del asegurado (`RadicarReembolsoUseCase.java:52,61`). Un reenvío con otra factura da 409 (`Reembolso.java:118-124`). |
| Pago fuera de la transacción | ✅ | La radicación no llama al banco. `ProcesarPagosPendientesUseCase` no tiene `@Transactional` y guarda cada reembolso por separado con `@Version` (`:131-172`). El ciclo es secuencial por pod (`fixedDelay`, `ProcesadorPagosScheduler.java:25`) y hay pausa de 400 ms entre pagos (como máximo 4 req/s). |
| Deducible sin aplicar de más | ✅ | `FOR UPDATE` (`AseguradoR2dbcRepository.java:12`) dentro de `@Transactional` en Radicar y en Resolver. Hay `CHECK` de tope en la BD (`ck_asegurado_deducible`, V1) y una invariante en `Asegurado.validarConsumido` (`Asegurado.java:74`). |
| CUFE sin distinguir mayúsculas, con índice usable | ✅ | `Cufe.java:22` usa `toLowerCase(Locale.ROOT)`. En V1 la columna es `ascii_bin` con `CHECK(cufe = LOWER(cufe))` y `UNIQUE(cufe)`. La búsqueda es por igualdad, sin `LOWER()` sobre la columna. |
| Datos sensibles | ✅ | El diagnóstico solo lo ven el dueño o el auditor (`Usuario.java:53-55`, `DetalleReembolsoRestMapper.java:78`). El documento y la cuenta siempre van enmascarados (`DetalleReembolsoRestMapper.java:80,96`). `ReembolsoResponse` no incluye ningún dato sensible. Ningún log escribe diagnóstico, documento ni cuenta: los 13 `log.*` de `src/main` solo registran códigos, estados y nombres de clase. |
| Acceso por rol (4.2) | ✅ | POST solo para el asegurado propio, si no 403 (`Usuario.java:32-36`). La revisión solo para el auditor, si no 403 (`:39-43`). El GET está abierto al dueño, al auditor y a operaciones; un asegurado que consulta un reembolso ajeno recibe 404 (`:46-50`, ADR-021.4). Sin encabezado o con uno mal formado: 401 (`:22-29`). |

## 3. Hallazgos priorizados

### Bloqueantes
Ninguno.

### Mayores

**M-1. Falta cobertura de pruebas del procesador de pagos y de `CambioPago` (T-07).**
- **Criterio:** §10, pruebas por capa y escenarios feliz, de error y de borde por cada RN (RN-15, RN-16 y RN-17).
- **Evidencia:** `grep -rl "ProcesarPagosPendientes\|CambioPago\|DetalleReembolsoRestMapper\|BancoCordilleraSimulado" src/test` sale vacío. Ninguna prueba cubre `ProcesarPagosPendientesUseCase.java` ni `CambioPago` / `ResultadoEnvio.cambioPago()` / `TransferenciaConsultada.cambioPago()`, que tienen la lógica de "pagar una sola vez".
- **Por qué importa:** es el requisito central de la Parte 2. Hoy solo lo cubre la prueba de contrato del adaptador (`BancoCordilleraHttpAdapterContratoTest`, 11 pruebas en verde).
- **Corrección sugerida:**
  - Pruebas con StepVerifier de `ProcesarPagosPendientesUseCase` para estos casos: 202 pasa a enviado; `referencia_repetida` pasa a enviado sin un segundo POST; `datos_invalidos` pasa a `pago_rechazado`; `PasarelaNoDisponibleException` deja el reembolso sin `guardar` y el lote sigue; en conciliación, `exitosa` pasa a `pagado`, `rechazada` a `pago_rechazado` y una lista vacía no cambia nada; y que se use la misma referencia en dos ciclos (`verify(banco, times(2)).enviar(argThat(t -> t.referenciaCliente().equals("RE7102")))`).
  - Pruebas de dominio de `CambioPago.aplicarA` con un estado distinto de `pago_en_proceso`, que debe dar `ConflictoException`.
  - Prueba de `DetalleReembolsoRestMapper` que verifique que operaciones no recibe el diagnóstico y que documento y cuenta van con los últimos 4 dígitos.
- **Responsable:** `tester`. Está en curso según el encargo; si no está antes de la entrega, debe quedar registrado en DECISIONES.

### Menores

**m-1. `ORDER BY actualizado_en` no aprovecha el índice `(estado, id)`.**
- **Criterio:** §5 y RNF de volumen (R8).
- **Evidencia:** `ReembolsoR2dbcRepository.java:16` (`WHERE estado = 'pago_en_proceso' ORDER BY actualizado_en, id LIMIT :limite`) frente a `V1__crear_tablas.sql`, donde el índice es `INDEX idx_reembolso_estado (estado, id)`.
- **Por qué:** el filtro usa el índice, pero el orden obliga a un filesort de todos los `pago_en_proceso` en cada ciclo de 10 s. Con el backlog de diciembre de R4 (unas 64.800 filas) eso son lecturas innecesarias.
- **Corrección:**
  - Opción 1: ordenar por `id` (`ORDER BY id`), que cubre el índice actual.
  - Opción 2: cambiar el índice a `(estado, actualizado_en, id)` en una migración V4.
  - Cualquiera de las dos debe reflejarse en el comentario de la línea 15.
- **Responsable:** `desarrollador`.

**m-2. Las clases `@Repository` del asegurado y de la tarifa no tienen pruebas de adaptador.**
- **Criterio:** §10, pruebas por capa (adaptador de persistencia).
- **Evidencia:** `grep -rl "AseguradoPersistenceAdapter\|TarifaPersistenceAdapter" src/test` sale vacío. Solo existe `ReembolsoPersistenceAdapterTest`.
- **Corrección:** una prueba con Mockito del `R2dbcRepository` por adaptador que verifique `buscarParaActualizar` y el mapeo a dominio, y `actualizarDeducible` con sus argumentos.
- **Responsable:** `tester`.

**m-3. Un `ConflictoException` del procesador de pagos se registra en ERROR.**
- **Criterio:** §7, nivel de log (WARN para negocio).
- **Evidencia:** `ProcesarPagosPendientesUseCase.java:55-58`. El `onErrorResume` genérico registra en ERROR con stacktrace cualquier error, incluido el `ConflictoException` de `CambioPago.aplicarA`.
- **Contexto:** la decisión está tomada en ADR-023.3, por eso es solo Menor.
- **Corrección opcional:** agregar un `onErrorResume(NegocioException.class, …)` en WARN, con el código del error, antes del genérico.
- **Responsable:** `desarrollador`.

## 4. Lo que no se pudo verificar

- **Escaneo de vulnerabilidades (OWASP dependency-check):** no se corrió por tiempo. Queda en R12; las versiones las gestiona el BOM de Boot 4.2.0.
- **SQL real, `FOR UPDATE`, constraints y Flyway contra MySQL:** no se probaron de forma automática por ADR-001 y R7. No se levantó la app en esta revisión; la verificación manual está en `docs/EVIDENCIA-PRUEBAS.md`.
- **Comportamiento con varios pods** (dos procesadores enviando el mismo pago): solo se verificó por análisis. La referencia fija hace que el segundo envío reciba `referencia_repetida` y no duplique el pago. El riesgo de 429 está en R5.
- **Trabajo en curso**, no evaluado como hallazgo:
  - las pruebas de T-07 y T-08 del tester (ver M-1);
  - la medición T-09 en `src/test/java/com/ias/prueba/carga/` (`MedicionRadicacion.java`, `Resultado.java`), que ya compila dentro del build en verde.
- **Complejidad ciclomática exacta:** se revisó a mano en los métodos con lógica (casos de uso, `Usuario`, `Reembolso`, el adaptador del banco y los handlers), sin herramienta automática.
