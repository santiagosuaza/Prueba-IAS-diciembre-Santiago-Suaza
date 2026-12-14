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

---

# Revisión del login y de ADR-017

> Revisor: agente `revisor` (solo lectura). Fecha: 2026-12-14, alrededor de las 16:00. Alcance: commits `e8dda00` (ADR-017, paquetes por agregado), `2dcbd62` (feat login), `d9676a5` (ADR-018 + README) y `4bb38ba` (pruebas del login), contra `docs/CRITERIOS-REVISION.md`. ADR-018 (endpoint fuera del alcance literal, usuarios de demo en configuración, sin límite de intentos) y ADR-006 (secreto por defecto de desarrollo) se tratan como decisiones documentadas.

## L1. Veredicto

**⚠️ Cumple con observaciones. No hay hallazgos bloqueantes.** `clean build` en verde con **139 pruebas, 0 fallos, 0 errores y 0 omitidas** (91 previas + 48 del login). Todas las revisiones automáticas salen limpias. La seguridad del login está bien resuelta:

| Punto de seguridad pedido | Estado | Evidencia |
|---|---|---|
| La clave no llega a logs ni respuestas | ✅ | `LoginRequest.java:16-19` (`toString` con `clave=****`); `AutenticacionExceptionHandler.java:26` solo loguea el usuario (saneado de `\r\n`); `ErroresValidacion.java:29-31` devuelve campo y motivo, nunca el valor rechazado; `GlobalExceptionHandler.java:45` loguea `getReason()`, no el cuerpo. grep `log.*(clave\|token\|request)` en `src/main` → vacío |
| 401 idéntico para usuario inexistente y clave mala | ✅ | Ambos casos salen como `Mono.empty()` del mismo `return` (`CredencialesConfiguracionAdapter.java:48`) y como la misma excepción con un mensaje constante (`IniciarSesionUseCase.java:27`, `CredencialesInvalidasException.java:11`). La respuesta no lleva el usuario (`AutenticacionControllerTest`: `$.usuario` no existe) |
| Mismo tiempo en los dos casos | ✅ | Si el usuario no existe, se compara contra un hash ficticio del mismo codificador (`CredencialesConfiguracionAdapter.java:34,46-47`), con coste 10 igual que los hashes del yml (`$2a$10$`). Hay prueba con `verify(...matches("demo1234", HASH_FICTICIO))` |
| BCrypt fuera del event loop | ✅ | `CredencialesConfiguracionAdapter.java:39-41` (`fromCallable` + `subscribeOn(boundedElastic)`). Una prueba comprueba el nombre del hilo (`dadoCredenciales_cuandoAutentica_entoncesComparaLaClaveFueraDelEventLoop`) |
| Solo `POST /auth/login` es público | ✅ con observación | `SeguridadConfig.java:39`: `pathMatchers(HttpMethod.POST, "/auth/login")`. Otros métodos y rutas de `/auth/**` caen en `anyExchange().authenticated()` (línea 41). Falta una prueba automatizada (ver Me-L3) |
| Token válido para el decoder existente | ✅ | `JwtEmisorAdapter.java:31` usa `JwtConfig.clave(...)` y las mismas claims (`sub`, `agencia`, `rol`, `iat`, `exp`). `JwtEmisorAdapterTest` lo decodifica con `new JwtConfig().jwtDecoder(SECRETO)` real, lo convierte con `conversorJwt()` y obtiene `ROLE_ANALISTA`. Con otro secreto da `BadJwtException` |
| Hashes en `application.yml`, no claves | ✅ | `application.yml:35-39`: cinco `{bcrypt}$2a$10$...`. grep `clave:` sin `{bcrypt}` → vacío. Comprobé con jshell y `spring-security-crypto-7.2.0` que **los cinco hashes coinciden con `demo1234`** (la prueba solo cubre el de `l.rendon`) |

## L2. Tabla por sección de `docs/CRITERIOS-REVISION.md`

| Sección | Estado | Evidencia |
|---|---|---|
| 1. Arquitectura (ADR-017) | ✅ | El árbol de `src/main/java/com/ias/prueba` coincide con la estructura obligatoria: `domain/model/{analista,asociado,libranza,pagadora,seguro,solicitud}`, con `gateways/` donde hay puertos; `application/usecase/{autenticacion,solicitud}`; `infrastructure/entrypoints/web/{autenticacion,solicitud,error}`; `drivenadapters/{r2dbc/{asociado,solicitud},configuracion}`. grep de imports de framework en `/domain/` → vacío; `import reactor` fuera de `/gateways/` → vacío; `@Table\|ReactiveCrudRepository` fuera de `/drivenadapters/` → vacío; grep de paquetes viejos (`domain.port`, `entrypoint.rest`, `infrastructure.persistence`) en `src` → vacío. Las pruebas siguen el mismo árbol. Observación: `JwtEmisorAdapter` implementa un gateway pero está en `security/` (Me-L4) |
| 2. Controllers | ✅ | `AutenticacionController.java:27-31`: `@Valid @RequestBody LoginRequest` → caso de uso → mapper → `ResponseEntity.ok`. Sin `if`; solo DTOs (`record`) |
| 3. Casos de uso | ✅ | `IniciarSesionUseCase.java:26-29`: un único `ejecutar`, de 3 líneas; `switchIfEmpty(Mono.error(() -> ...))`. `map` es correcto porque `EmisorTokenPort.emitir` es síncrono (`EmisorTokenPort.java:9`). Inyección por constructor. Sin `@Transactional` porque no toca la BD (está justificado en el javadoc, línea 12). Sin imports de HTTP, R2DBC ni REST (grep vacío) |
| 4. Dominio | ✅ | `AnalistaAcreditado.java:8-14` y `TokenAcceso.java:8-16` son value objects con invariantes en el constructor compacto (`requireNonNull`, no vacío, vigencia > 0), sin setters y solo con `java.*`. Los puertos `CredencialesPort` y `EmisorTokenPort` están en `analista/gateways` |
| 5. Persistencia | N/A | El login no persiste (ADR-018: usuarios en configuración). El adaptador de configuración solo lee datos y compara |
| 6. DTOs y mapeos | ✅ | `dto/in/LoginRequest` con `@JsonIgnoreProperties(ignoreUnknown = true)` (línea 10) y `@NotBlank @Size` (líneas 13-14); `dto/out/LoginResponse` en snake_case; `AutenticacionRestMapper.java:15-17` solo copia campos. El grep `-L` de `dto/in` → vacío |
| 7. Manejo de errores | ✅ | `CredencialesInvalidasException` (hereda de `NegocioException`) → 401 `ProblemDetail` (`AutenticacionExceptionHandler.java:24-30`) en WARN; 400 por validación o JSON mal formado; 500 genérico sin traza (las tres cosas están probadas en `AutenticacionControllerTest`). Separar el handler con `@Order(HIGHEST_PRECEDENCE)` (línea 19) respeta el límite de 10 métodos de `GlobalExceptionHandler` (§9) |
| 8. Null-safety | ✅ | grep `.get()\|get(0)\|Mono.just(null\|return null` → vacío. `Optional.ofNullable(usuarios.get(usuario))` + `Mono::justOrEmpty` (`CredencialesConfiguracionAdapter.java:41,45`); `usuarios == null ? List.of()` (`SeguridadProperties.java:14`) |
| 9. Calidad | ✅ | Clases nuevas: la más grande tiene 54 líneas (`CredencialesConfiguracionAdapter`); ningún método pasa de 12 líneas y la complejidad máxima es 2 (`SeguridadProperties` con `?:`; `TokenAcceso` con 2 `if`). Sin duplicación relevante |
| 10. Pruebas | ✅ con observación | 48 pruebas nuevas por capa: dominio (`AnalistaAcreditadoTest`, `TokenAccesoTest`, `CredencialesInvalidasExceptionTest`), caso de uso con StepVerifier, adaptadores (`CredencialesConfiguracionAdapterTest`, `JwtEmisorAdapterTest`), controller con `bindToController`, DTO, mapper y handler. Todas siguen el patrón BDD `dado_cuando_entonces` con `// Dado/Cuando/Entonces`. Hay bordes (50/72 caracteres) con `@ParameterizedTest`. Sin `@SpringBootTest`, `.block()` ni `assertNotNull` (grep vacío). Faltan la prueba de la cadena de seguridad (Me-L3) y la de la vigencia inválida (Me-L1) |
| 11. Seguridad | ⚠️ | Login: ✅ (tabla L1). Pero el criterio "sin secretos hardcodeados" choca con el secreto JWT por defecto en `application.yml:31` (Ma-L1), que ahora firma también los tokens del login. Falta registrar en RIESGOS el riesgo de fuerza bruta (Me-L5) |
| 12. Build | ✅ | `.\gradlew.bat clean build` → `BUILD SUCCESSFUL in 38s`, 139/139. No hay dependencias nuevas: `spring-security-crypto` y `NimbusJwtEncoder` ya vienen con los starters de security y oauth2-resource-server |

### Salida de las revisiones automáticas (desde `prueba/`, 2026-12-14)
```
== 1 dominio frameworks            (vacío)
== 2 reactor fuera de gateways     (vacío)
== 3 application HTTP/R2DBC/REST   (vacío)
== 4 @Table fuera de drivenadapters(vacío)
== 5 bloqueos                      (vacío)
== 6 null                          (vacío)
== 7 MethodArgumentNotValidException (vacío)
== 8 sysout: solo src/test/.../herramientas/GenerarToken.java:30,33 (CLI de ADR-006, no es defecto)
== 9 secretos
IniciarSesionUseCase.java:22,28 / AutenticacionRestMapper.java:9 / AnalistaAutenticado.java:12  (falsos positivos: "token" en nombres)
application.yml:8,13   password: ${DB_PASSWORD:app}
application.yml:31     secreto: ${JWT_SECRET:un-secreto-local-de-al-menos-32-bytes-0123}   -> Ma-L1
== 9b clave: sin {bcrypt} en resources (vacío)
== 10 @Autowired                   (vacío)
== 11 dto/in sin JsonIgnoreProperties (vacío)
== 12 @SpringBootTest/@WebFluxTest/@DataR2dbcTest (vacío)
== 13 .block() en pruebas          (vacío)
== 14 assertNotNull                (vacío)
== 15 Mono/Flux sin StepVerifier   (vacío)
== 16 tamaño (top): RadicarSolicitudUseCase 108, GlobalExceptionHandler 106, SolicitudPersistenceMapper 72, SolicitudRestMapper 69, JwtConfig 67
== 17 paquetes anteriores a ADR-017 en src (vacío)
== 18 log de clave/token/request   (vacío)
jshell (spring-security-crypto 7.2.0): los 5 hashes del yml -> matches("demo1234") = true
clean build: BUILD SUCCESSFUL in 38s · tests 139 · fallos 0 · errores 0 · omitidas 0
```

## L3. Hallazgos priorizados

**Bloqueantes: ninguno.**

### Ma-L1 · Mayor · Sin secretos hardcodeados (§11) · `desarrollador`
- **Dónde:** `prueba/src/main/resources/application.yml:31`, `secreto: ${JWT_SECRET:un-secreto-local-de-al-menos-32-bytes-0123}`. El comentario de la línea 28 dice "Sin valor por defecto", lo que contradice la línea 31.
- **Por qué:** es una decisión documentada (ADR-006, línea 25), pero contradice un criterio obligatorio, y el login la agrava. Si la app arranca sin `JWT_SECRET`, firma y acepta tokens con un secreto público en el repositorio: cualquiera puede fabricar un token de cualquier agencia (R14) sin pasar por `/auth/login`. Un evaluador lo ve con el grep de secretos del criterio §11. Además, la revisión anterior afirmaba "`JWT_SECRET` sin valor por defecto" y ya no es cierto (el valor por defecto llegó en `5159959`).
- **Corrección sugerida:** quitar el valor por defecto (`secreto: ${JWT_SECRET}`). El README ya define `$env:JWT_SECRET` (línea 31) y `JwtConfig.clave` falla al arrancar si falta o es corto. Si se quiere mantener la comodidad del IDE, pasarlo a un perfil `local` (`application-local.yml`) y corregir el comentario de la línea 28. Actualizar ADR-006.
- **Estado: Aceptado por decisión de Santiago (ADR-006).** Se mantiene el valor por defecto para poder arrancar desde IntelliJ sin configurar nada durante la prueba. Riesgo asumido: con el login, si la app arranca sin `JWT_SECRET`, cualquiera con el repositorio puede fabricar tokens válidos de cualquier agencia; queda en R14 de `docs/RIESGOS.md` y `MATRIZ-RIESGOS.md`. Sí se corrigió el comentario de `application.yml` (ahora dice que el valor por defecto es conocido, solo de desarrollo, y que todo despliegue real debe definir `JWT_SECRET`).

### Me-L1 · Menor · Configuración validada al arrancar / errores (§7, §8) · `desarrollador` (+ `tester` para la prueba). Hallazgo conocido del tester
- **Dónde:** `JwtEmisorAdapter.java:33`: `Duration.ofHours(propiedades.jwt().vigenciaHoras())` sin validar. `SeguridadProperties.java:17`: `int vigenciaHoras` (si falta la propiedad, vale 0). `TokenAcceso.java:13`: `expiraEnSegundos <= 0` lanza `IllegalArgumentException`.
- **Por qué:** con `vigencia-horas` en 0, negativa o ausente, la app arranca bien, pero **cada login responde 500 "Error interno"**: la excepción salta en `emitir`, dentro del `map` de `IniciarSesionUseCase.java:28`, y llega a `GlobalExceptionHandler.inesperado`. Un error de configuración debería fallar al arrancar. Lo mismo pasa con un hash del yml sin prefijo `{bcrypt}`: comprobé con jshell que `DelegatingPasswordEncoder.matches` lanza `IllegalArgumentException` y daría 500 solo para ese usuario. Se clasifica como Menor porque con la configuración entregada (`vigencia-horas: 8` y los cinco hashes válidos) no ocurre.
- **Corrección sugerida:** en el constructor de `JwtEmisorAdapter`, o en el constructor compacto de `SeguridadProperties.Jwt`, `if (vigenciaHoras <= 0) throw new IllegalStateException("seguridad.jwt.vigencia-horas debe ser positiva")`, igual que `JwtConfig.clave` con el secreto corto. Opcionalmente, en `CredencialesConfiguracionAdapter`, exigir que cada `clave` empiece por `{bcrypt}`. Prueba (`tester`): `dadoVigenciaCero_cuandoSeCreaElEmisor_entoncesIllegalState` con `@ParameterizedTest` (0, -1).

### Me-L2 · Menor · Datos sensibles en logs (§7, §11), preventivo · `desarrollador`
- **Dónde:** `SeguridadProperties.java:17`: `record Jwt(String secreto, int vigenciaHoras)` usa el `toString()` automático, y `SeguridadProperties` (línea 11) lo incluye en el suyo.
- **Por qué:** `UsuarioDemo` sí oculta el hash (líneas 23-26), pero `Jwt` imprimiría el secreto HS256 completo en cualquier `log.debug("{}", propiedades)` o en un mensaje de error de binding. Hoy nadie lo loguea (grep vacío) y actuator solo expone `health`, así que es preventivo.
- **Corrección sugerida:** sobrescribir `Jwt.toString()` → `"Jwt[secreto=****, vigenciaHoras=" + vigenciaHoras + "]"`.

### Me-L3 · Menor · Pruebas por capa (§10): cadena de seguridad · `tester`
- **Dónde:** `SeguridadConfig.java:39-41`. Ninguna prueba ejercita la cadena (ya era Me-1). Ahora hay una regla nueva de `permitAll`.
- **Por qué:** que solo `POST /auth/login` sea público, y que `GET /auth/login` u otras rutas de `/auth/**` respondan 401, solo está respaldado por la prueba manual de ADR-018. Una regresión (por ejemplo, `"/auth/**"` sin método) no la detectaría ninguna prueba.
- **Corrección sugerida:** `WebTestClient.bindToController(new AutenticacionController(...)).webFilter(new WebFilterChainProxy(new SeguridadConfig().cadenaSeguridad(ServerHttpSecurity.http(), conversor)))`, con casos POST sin token → 200, GET sin token → 401 y POST `/auth/otra` → 401. Si no hay tiempo, mostrar el curl en la sustentación.

### Me-L4 · Menor · Estructura de paquetes (§1) · `desarrollador` (opcional)
- **Dónde:** `infrastructure/security/JwtEmisorAdapter.java:25` implementa `EmisorTokenPort` (un gateway de salida).
- **Por qué:** la estructura obligatoria pone en `drivenadapters/<tecnología>/` el "adapter (implementa el gateway)" y reserva `security/` para la cadena de seguridad. ADR-018 documenta la ubicación, y el motivo real es reutilizar `JwtConfig.clave` y `CLAIM_ROL`, que son package-private. No contradice la regla de dependencia: es solo coherencia con la convención de ADR-017.
- **Corrección sugerida:** moverlo a `drivenadapters/jwt/JwtEmisorAdapter` y hacer públicos `JwtConfig.clave`/`CLAIM_ROL` (o extraerlos a una clase `ClaveJwt` en `security`). O bien dejarlo y explicarlo en la sustentación.

### Me-L5 · Menor · Documentación de riesgos (§11) · `desarrollador`
- **Dónde:** `docs/RIESGOS.md`: grep de `login`, `fuerza bruta` y `ADR-018` → vacío. ADR-018 ("Qué acepto a cambio") reconoce que no hay límite de intentos.
- **Por qué:** el riesgo aceptado debería estar en el registro de riesgos, que es donde lo buscará el evaluador.
- **Corrección sugerida:** añadir R18: "Fuerza bruta contra `POST /auth/login` (sin bloqueo ni rate limit)". Mitigaciones: BCrypt de coste 10 (unos 100 ms por intento), 401 genérico, log WARN con el usuario. Futuro: IdP corporativo, o rate limit por IP con Redis.

### Me-L6 · Menor · Documentación tras ADR-017 · `tester`
- **Dónde:** `docs/EVIDENCIA-PRUEBAS.md:19-24` todavía lista `infrastructure.entrypoint.rest.*` e `infrastructure.persistence.*`, y el total de la línea 27 es 91.
- **Por qué:** ADR-017 solo exime a `PLAN.md` y `REVISION.md` de las rutas anteriores. La sección nueva (línea 60) da 139, así que el documento se contradice.
- **Corrección sugerida:** actualizar los nombres de paquete de la tabla, o marcarla como "estado a las 09:59, antes de ADR-017".

## L4. Lo que no se pudo verificar

- **Comportamiento HTTP real de la cadena** (POST público, GET → 401, token de `x.auditor` → 403, tiempos similares en los 401): no arranqué la app. La instancia del puerto 8080 es de Santiago y no la usé. Me baso en la prueba manual registrada en ADR-018 (puerto 8090) y en las pruebas unitarias.
- **La igualdad de tiempos** solo la verifiqué por código: las dos ramas hacen un `matches` BCrypt del mismo coste. No hice una medición estadística.
- **Escaneo de vulnerabilidades** de `spring-security-crypto` y Nimbus: no se ejecutó (sigue siendo R17).
- **README y COMO-EXTENDER tras ADR-017:** solo comprobé con grep que no queden rutas viejas (sin coincidencias en README, COMO-EXTENDER, `docs/*.md` ni `.claude`, salvo EVIDENCIA-PRUEBAS, ver Me-L6). No los revisé línea por línea.

## L5. Estado tras las correcciones

Corregidos: Me-L1, Me-L2, Me-L5, Me-L6. Aceptados: Ma-L1 (decisión de Santiago), Me-L3 (cadena de seguridad cubierta por prueba manual, como Me-1 de la revisión anterior), Me-L4 (ADR-018 documenta por qué el emisor vive en security/).

Verificación: `.\gradlew.bat clean build` en verde con 143 pruebas, 0 fallos, 0 errores y 0 omitidas (139 + 2 de Me-L1 + 2 de Me-L2).
