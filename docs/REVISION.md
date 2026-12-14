# Revisión de código: T-01 a T-08 (`/revisar todo`)

> Revisor: agente `revisor` (solo lectura). Fecha: 2026-12-14, alrededor de las 10:05. Alcance: `prueba/` completo + `COMO-EXTENDER.md` contra el código. Fuera de alcance por instrucción: README.md, BITACORA.md, `docs/adr/` (T-09 en curso).

## 1. Veredicto

**⚠️ Cumple con observaciones.** **No hay hallazgos bloqueantes.** Build en verde: 91 pruebas, 0 fallos (incluye las pruebas de T-06 que el tester escribió en paralelo). Los seis criterios que más pesan se cumplen y tienen evidencia:

| Criterio del enunciado | Estado | Evidencia |
|---|---|---|
| Aislamiento por agencia (404 idéntico) | ✅ | `SolicitudR2dbcRepository.java:9` (`findByIdAndAgencia`), `ConsultarSolicitudUseCase.java:32-36` (agencia en la consulta + `filter(esVisiblePara)` + un único `NoEncontradoException(NO_ENCONTRADA)` constante), `Solicitud.java:37-40`, `GlobalExceptionHandler.java:60-66` (mensaje fijo, log sin id). Pruebas: `ConsultarSolicitudUseCaseTest` (otra agencia, puerto defectuoso, inexistente → mismo error), `SolicitudPersistenceAdapterTest` (Ag07 → vacío) |
| Cálculo del Anexo C | ✅ | `CuotaFrancesa.java:14-24` (BigDecimal, DECIMAL128, HALF_UP), `SeguroVidaDeudor.java:20-26`, `Compromiso.java:22-25` (comparación exacta, sin redondear). Pruebas: 724.042 en `SimuladorLibranzaTest:36`, `RadicarSolicitudUseCaseTest:79`, `SolicitudControllerTest:81`; bordes 50 % exacto y 50 % + 1 peso, 40 % exacto |
| 422 sin escrituras | ✅ | `RadicarSolicitudUseCase.java:59-61`: `calcularOferta` (puro) va antes de cualquier escritura o consecutivo. Prueba: `RadicarSolicitudUseCaseTest:216-220` (`never()` en registrar, actualizar, consecutivos y guardar) |
| Datos personales fuera de logs y cachés | ✅ | Únicos logs: `RadicarSolicitudUseCase.java:62` (id, agencia, analista) y `GlobalExceptionHandler.java:33-95` (solo nombres de campo, códigos o nombre de clase). Sin caché: `grep -rniE "cache\|redis" src/main build.gradle` → vacío (ADR-008) |
| Nada bloqueante en la cadena | ✅ | grep de `.block(`/`subscribe(`/`Thread.sleep`/`toFuture().get` → vacío. `ConsecutivoAdapter` usa `DatabaseClient` reactivo |
| 401/403 | ✅ con observación | `SeguridadConfig.java:26-40` (`hasRole("ANALISTA")`, resource server JWT), `JwtConfig.java:54-58` (exige claim agencia). Verificado con curl (EVIDENCIA-PRUEBAS.md:47), sin prueba automatizada de la cadena (ver Me-1) |

## 2. Tabla por sección de `docs/CRITERIOS-REVISION.md`

| Sección | Estado | Evidencia |
|---|---|---|
| 1. Arquitectura | ✅ | Árbol `domain/{model,exception,port}`, `application/usecase`, `infrastructure/{entrypoint/rest,persistence,security,config}`. grep de imports de framework en `/domain/` → vacío; `import reactor` fuera de `/port/` → vacío; `@Table\|ReactiveCrudRepository` fuera de `/persistence/` → vacío |
| 2. Controllers | ✅ | `SolicitudController.java:39-54`: sin `if`, `@Valid @RequestBody`, solo DTOs, `201 + Location`. Handler de WebFlux correcto: `WebExchangeBindException` (`GlobalExceptionHandler.java:37`); `MethodArgumentNotValidException` → sin coincidencias |
| 3. Casos de uso | ✅ | Un caso de uso por clase con `ejecutar(...)`; pasos privados con nombre de negocio (`calcularOferta`, `registrarOActualizar`, `registrarNuevo`, `radicar`), `flatMap` donde el paso devuelve `Mono`. Inyección por constructor; `@Autowired` → vacío. Sin imports de HTTP, R2DBC ni DTOs REST en `/application/` (grep vacío) |
| 4. Dominio | ✅ | Reglas como métodos del modelo: `Solicitud.estadoAl/esVisiblePara/radicar`, `Compromiso.exigirNoSuperar/supera`, `ParametrosLibranza.validarMontoYPlazo`, `Pagadora.exigirConvenioVigente/segmentoAplicable`, `Asociado.actualizarCon`, `DocumentoIdentidad.enmascarado`. Records inmutables con `requireNonNull`; sin setters |
| 5. Persistencia | ✅ | `ReactiveCrudRepository` + adaptadores que devuelven dominio. `@Transactional` en `RadicarSolicitudUseCase.java:57` y `@Transactional(readOnly = true)` en `ConsultarSolicitudUseCase.java:31`, ambos sobre métodos que devuelven `Mono`. Flyway `V1__crear_tablas.sql`, `V2__semilla.sql` |
| 6. DTOs y mapeos | ✅ | `dto/in` (2 records, ambos con `@JsonIgnoreProperties(ignoreUnknown = true)`: el grep `-L` sale vacío), `dto/out` (4 records), mappers REST y de persistencia separados y sin reglas |
| 7. Manejo de errores | ✅ | 400 (`WebExchangeBindException`, `ServerWebInputException`, `DatoInvalidoException`), 401 (`AuthenticationException`), 404, 409 (`DuplicateKeyException`, `OptimisticLockingFailureException`), 422, 500 genérico. `include-stacktrace: never`, `include-message: never` (`application.yml:19-20`). WARN para negocio, ERROR para inesperado |
| 8. Null-safety | ✅ con observación | grep `.get()\|get(0)\|Mono.just(null\|return null` → vacío. Celular nulo con `Optional` (`Contacto.java:14-16`). Ver Me-3 (`ConsecutivoAdapter.java:38`) |
| 9. Calidad | ✅ | Clase más grande: `RadicarSolicitudUseCase` 108 líneas; `GlobalExceptionHandler` 107 líneas y 10 métodos (justo en el límite). Ningún método pasa de 30 líneas; la complejidad más alta es 5 (`ParametrosLibranza.validarMontoYPlazo`: 2 `if` + 2 `||`), por debajo del límite de 6 |
| 10. Pruebas | ✅ con observación | 91 pruebas en verde (las 13 clases cubren dominio, caso de uso, controller con `bindToController`, mappers, adaptadores, handler y seguridad). Sin `@SpringBootTest/@WebFluxTest/@DataR2dbcTest`; sin `.block()` ni `assertNotNull` en las pruebas; todos los archivos con Mono/Flux usan StepVerifier o WebTestClient. Nombres BDD `dado_cuando_entonces` en todas las pruebas |
| 11. Seguridad | ✅ | `SecurityWebFilterChain` reactiva y stateless; `JWT_SECRET` sin valor por defecto (`application.yml:31`) y mínimo de 32 bytes (`JwtConfig.java:60-66`). grep de secretos: solo `${DB_PASSWORD:app}` (`application.yml:8,13`), que es el usuario local del docker-compose del kit |
| 12. Build | ✅ | `./gradlew build` → `BUILD SUCCESSFUL`. Toolchain 21 (`build.gradle:10-14`), Boot 4.2.0, sin repositorios snapshot; solo springdoc lleva versión fija (`3.3.0`, permitido). Todas las dependencias se usan: security/oauth2 (`SeguridadConfig`, `JwtConfig`), actuator (expone `health`, permitida en `SeguridadConfig.java:23`), spring-jdbc + connector-j + flyway-mysql (Flyway), validation (DTOs) |

### Salida de las revisiones automáticas (desde `prueba/`)
```
== dominio con frameworks             (vacío)
== reactor en dominio fuera de port   (vacío)
== application con HTTP/R2DBC/REST    (vacío)
== @Table/Repository fuera de persist (vacío)
== bloqueos                           (vacío)
== .get()/get(0)/null en Reactor      (vacío)
== MethodArgumentNotValidException    (vacío)
== System.out/err/printStackTrace
src/test/java/com/ias/prueba/herramientas/GenerarToken.java:28  System.err.println("Uso: ...")
src/test/java/com/ias/prueba/herramientas/GenerarToken.java:31  System.out.println(generar(...))
   -> herramienta CLI de pruebas (ADR-006): su salida es el token y debe ir por stdout. No es un defecto.
== secretos
src/main/resources/application.yml:8,13  password: ${DB_PASSWORD:app}   (valor local del kit)
src/main/java/.../AnalistaAutenticado.java:12  (javadoc, falso positivo)
== @Autowired                         (vacío)
== dto/in sin JsonIgnoreProperties    (vacío)
== @SpringBootTest/@WebFluxTest/...   (vacío)
== .block() en pruebas                (vacío)
== assertNotNull en pruebas           (vacío)
== Mono/Flux sin StepVerifier         (vacío)
== tamaño (top): RadicarSolicitudUseCase 108, GlobalExceptionHandler 107, SolicitudPersistenceMapper 71, SolicitudRestMapper 69, JwtConfig 67
BUILD SUCCESSFUL · 91 pruebas · 0 fallos · 0 errores
```

## 3. Hallazgos priorizados

**Bloqueantes: ninguno.** No hay que corregir nada antes de entregar.

### Me-1 · Menor · Pruebas por capa (§10) / 401-403 · `tester`
- **Dónde:** `SeguridadConfig.java:26-40`. No hay prueba automatizada que ejercite la cadena (las de `JwtConfigTest` y `AnalistaAutenticadoTest` prueban las piezas por separado).
- **Por qué:** el 401 y el 403 son criterio de peso y hoy solo los respalda el curl manual (EVIDENCIA-PRUEBAS.md:47). Está aceptado en R5 y ADR-001, así que **no es un defecto**: es lo que un evaluador preguntaría.
- **Corrección sugerida:** en la sustentación, mostrar el curl (sin token → 401; rol `CAJERO` → 403). Si sobra tiempo, añadir una prueba con `WebTestClient.bindToController(...).webFilter(new WebFilterChainProxy(cadena))` y `SecurityMockServerConfigurers.mockJwt()` (ya está `spring-boot-starter-security-test`).

### Me-2 · Menor · Datos sensibles (§7, §11), preventivo · `desarrollador`
- **Dónde:** `DocumentoIdentidad.java:6`, `Contacto.java:6`, `Asociado.java:6`, `RadicarSolicitudComando.java:13`, `AsociadoRequest.java:19`.
- **Por qué:** el `toString()` automático de un `record` imprime el documento y el celular completos. Hoy ningún log imprime estos objetos (verificado), pero un `log.info("{}", comando)` futuro, o un mensaje de excepción de Reactor que los incluya, repetiría el incidente del 1 de diciembre (R9).
- **Corrección sugerida (después de entregar, o mencionarlo en la sustentación como mitigación futura):** sobrescribir `toString()` en `DocumentoIdentidad` y `Contacto` para que devuelvan el valor enmascarado.

### Me-3 · Menor · Null-safety en Reactor (§8) · `desarrollador`
- **Dónde:** `ConsecutivoAdapter.java:38`: `.map(row -> row.get(COLUMNA, Long.class))`.
- **Por qué:** si el driver no devuelve la clave generada, `map` recibe `null` y Reactor lanza un NPE que termina en 500 "Error interno". El riesgo es bajo porque se probó a 8 rps con 480/480 respuestas 201 (`docs/evidencia/rendimiento-post.txt`).
- **Corrección sugerida:** `.mapNotNull(row -> row.get(COLUMNA, Long.class))` + `.switchIfEmpty(Mono.error(() -> new IllegalStateException("Sin consecutivo")))`.

### Me-4 · Menor · Documentación (`COMO-EXTENDER.md`) · `desarrollador`
La guía **coincide con el código real**. Se comprobó:
- los nombres: `ReglaSeguro.aplicar(SolicitudCredito)`, `SeguroVidaDeudor`, `LibranzaProperties.seguroVidaDeudorPorMilMensual`, `ParametrosLibranza.seguroVidaPorMil`, `LibranzaConfig.parametrosLibranza/seguroVidaDeudor/simuladorLibranza(List<ReglaSeguro>)`, `SolicitudCredito.datos()/monto()`, `DatosLaborales.tipoContrato()`, `ReglaNegocioException(CodigoRechazo, String)`, `@JsonNaming` en `RadicarSolicitudRequest`, `SolicitudRestMapper.aComando/aSeguros`, `SolicitudPersistenceMapper.aEntidad/aOferta/valorSeguroVida`, `SolicitudEntity.seguroVidaDeudor`, `V1`/`V2`;
- la aritmética: 748.042 = 724.042 + 24.000; 26.929.512 = 748.042 × 36; (950.000 + 748.042) ÷ 4.200.000 = 0,4043.

Solo hay una imprecisión:
- **Dónde:** `COMO-EXTENDER.md:3` ("después de cada paso debe compilar `compileJava`"), pasos 2 (línea 53) y 7 (línea 115).
- **Por qué:** al añadir un componente a los records posicionales `ParametrosLibranza` y `RadicarSolicitudComando`, `compileJava` pasa, pero las pruebas dejan de compilar. Los constructores están en `src/test/.../DatosPrueba.java:25`, `RadicarSolicitudUseCaseTest.java`, `SimuladorLibranzaTest.java` y `SolicitudPersistenceAdapterTest.java`. La guía solo avisa de esto en el paso 4.
- **Corrección sugerida:** en los pasos 2, 7 y 8, añadir "actualiza también los constructores en las pruebas (`DatosPrueba.parametros()`, etc.)".

### Me-5 · Menor · Formato de error del 401/403 de la cadena (§7) · `desarrollador` (opcional)
- **Dónde:** `SeguridadConfig.java:26-40`. No hay `authenticationEntryPoint` ni `accessDeniedHandler`.
- **Por qué:** el 401 y el 403 que emite la cadena salen sin cuerpo (solo con `WWW-Authenticate`), no como `ProblemDetail` como el resto de errores. El código HTTP es correcto, así que solo es una inconsistencia de formato.
- **Corrección sugerida:** no tocarlo a estas alturas; mencionarlo como mejora.

## 4. Lo que no se pudo verificar

- **Cadena de seguridad real, SQL de Flyway y consultas R2DBC contra MySQL:** no se arrancó la app ni se repitió el curl (soy de solo lectura y no había tiempo). Me baso en EVIDENCIA-PRUEBAS.md:47-49 y en la medición de rendimiento (480/480 respuestas 201, p95 de 50,1 ms en el POST).
- **Rollback de `@Transactional` y atomicidad de los consecutivos bajo concurrencia:** sin prueba de integración (ADR-001, R1, R5).
- **Escaneo de vulnerabilidades (OWASP dependency-check):** no se ejecutó; está anotado como R17 en `docs/RIESGOS.md`.
- **No revisados por instrucción:** README.md, BITACORA.md y `docs/adr/` (T-09 en curso); POSTMORTEM.md y MATRIZ-RIESGOS.md no se contrastaron línea por línea.
- **Pruebas de T-06:** el tester estaba escribiendo mientras revisaba (`ConsultarSolicitudUseCaseTest`, `ConsultaSolicitudRestMapperTest` y cambios en `SolicitudControllerTest` sin commitear). Compilaban y pasaban en el momento de la revisión, pero pueden cambiar después.
