# Evidencia de pruebas (T-01 a T-06 y login)

Fecha: 2026-12-14, 09:59 (T-06 añadida; T-01 a T-05 a las 09:55). Actualizada por la tarde con la estructura por agregado de ADR-017, el login (ADR-018) y las correcciones Me-L1/Me-L2 de la revisión. Comando: `.\gradlew.bat clean build` desde `prueba/` (JUnit 5 + Mockito + StepVerifier + `WebTestClient.bindToController`, sin contexto de Spring).

## Resultado real

```
> Task :test
BUILD SUCCESSFUL in 30s   (143 pruebas, 0 fallidas, 0 errores, 0 omitidas; conteo de build/test-results)
```

| Clase de prueba | Capa | Pruebas | Fallidas |
|---|---|---|---|
| `domain.model.libranza.SimuladorLibranzaTest` | Dominio | 12 | 0 |
| `domain.model.libranza.CompromisoTest` | Dominio | 10 | 0 |
| `domain.model.libranza.ParametrosLibranzaTest` | Dominio | 14 | 0 |
| `domain.model.analista.AnalistaAcreditadoTest` | Dominio | 6 | 0 |
| `domain.model.analista.TokenAccesoTest` | Dominio | 8 | 0 |
| `domain.exception.CredencialesInvalidasExceptionTest` | Dominio | 3 | 0 |
| `application.usecase.solicitud.RadicarSolicitudUseCaseTest` | Caso de uso | 7 | 0 |
| `application.usecase.solicitud.ConsultarSolicitudUseCaseTest` | Caso de uso | 7 | 0 |
| `application.usecase.autenticacion.IniciarSesionUseCaseTest` | Caso de uso | 3 | 0 |
| `infrastructure.entrypoints.web.solicitud.SolicitudControllerTest` | Controller | 14 | 0 |
| `infrastructure.entrypoints.web.solicitud.mapper.ConsultaSolicitudRestMapperTest` | Mapper REST | 2 | 0 |
| `infrastructure.entrypoints.web.solicitud.dto.in.RadicarSolicitudRequestTest` | DTO | 1 | 0 |
| `infrastructure.entrypoints.web.autenticacion.AutenticacionControllerTest` | Controller | 10 | 0 |
| `infrastructure.entrypoints.web.autenticacion.mapper.AutenticacionRestMapperTest` | Mapper REST | 2 | 0 |
| `infrastructure.entrypoints.web.autenticacion.dto.in.LoginRequestTest` | DTO | 2 | 0 |
| `infrastructure.entrypoints.web.error.GlobalExceptionHandlerTest` | Errores | 8 | 0 |
| `infrastructure.entrypoints.web.error.AutenticacionExceptionHandlerTest` | Errores | 2 | 0 |
| `infrastructure.drivenadapters.r2dbc.asociado.AsociadoPersistenceAdapterTest` | Persistencia | 4 | 0 |
| `infrastructure.drivenadapters.r2dbc.solicitud.SolicitudPersistenceAdapterTest` | Persistencia | 3 | 0 |
| `infrastructure.drivenadapters.configuracion.CredencialesConfiguracionAdapterTest` | Adaptador | 7 | 0 |
| `infrastructure.security.JwtConfigTest` | Seguridad | 7 | 0 |
| `infrastructure.security.AnalistaAutenticadoTest` | Seguridad | 2 | 0 |
| `infrastructure.security.JwtEmisorAdapterTest` | Seguridad | 7 | 0 |
| `infrastructure.config.SeguridadPropertiesTest` | Configuración | 2 | 0 |
| **Total** | | **143** | **0** |

Las 143 son las 91 de T-01 a T-06, las 48 del login (sección «Login») y 4 de las correcciones de la revisión del login: `JwtEmisorAdapterTest.dadoVigenciaNoPositiva_cuandoSeCreaElEmisor_entoncesIllegalState` (parametrizada con 0 y -1, Me-L1) y las 2 de `SeguridadPropertiesTest` (el `toString` no contiene el secreto, Me-L2).

## Criterios y escenarios cubiertos

| Criterio / RN | Prueba (capa) |
|---|---|
| Gherkin 1: Anexo C, 724.042, sin advertencias | `SimuladorLibranzaTest.dadoAso0001EnPag02_...OfertaDelAnexoC` (dominio); `RadicarSolicitudUseCaseTest.dadoAsociadoNuevoDelAnexoC_...` (caso de uso: SOL-26-003990, ASO-0006, vence 2026-12-21); `SolicitudControllerTest.dadoAsociadoDelAnexoC_...201ConLocation...` (201, `Location`, snake_case, `seguros.VIDA_DEUDOR` 7000, `total_a_pagar`) |
| Gherkin 2: 8 meses en A → B y 0.0145 | Parametrizada en `SimuladorLibranzaTest` (8 meses, 11 m 29 d → B; 12 m exactos → A); caso de uso y controller |
| Gherkin 3: > 50 % → 422 y no se guarda nada | `SimuladorLibranzaTest` (ASO-0003, 50 % exacto se ofrece, 50 % + 1 peso rechaza); `CompromisoTest`; caso de uso con `verify(never())` sobre `registrar`, `actualizar`, `siguienteAsociado`, `siguienteSolicitud` y `guardar`; controller 422 con `codigo` y `detalle` |
| Gherkin 4: AG-07 pide una de AG-12 → 404 idéntico a inexistente | `ConsultarSolicitudUseCaseTest`: el puerto se llama con `"AG-07"` y vacío → `NoEncontradoException("Solicitud no encontrada")`; puerto defectuoso que devuelve una de AG-12 → el dominio la descarta (mismo error); id `abc` → mismo error. `SolicitudControllerTest` parametrizada (`SOL-26-003989`, `SOL-26-999999`, `abc`) → 404 con cuerpo `{"title":"No encontrado","detail":"Solicitud no encontrada","status":404}` idéntico, sin `asociado` ni `trace` |
| RN-10 estado al leer (T-06) | Caso de uso con `Clock` fijo en Bogotá: vence 2026-12-11 consultada el 14 → `VENCIDA` con `radicadaLocal` 2026-12-11T10:00-05:00; vence 2026-12-21 → el 20 y el 21 `VIGENTE`, el 22 `VENCIDA` |
| RN-13 enmascarado (T-06) | `ConsultaSolicitudRestMapperTest`: "1020456789" → "XXXXXX6789", "3157782210" → "XXXXXX2210", sin celular → `null`, seguros como mapa, estado como nombre del enum; controller 200 con `total_a_pagar`, `plazo_meses`, `asociado.tipo_documento` |
| 401 sin autenticación (T-06) | `GlobalExceptionHandlerTest`: `AuthenticationCredentialsNotFoundException` → 401 "No autenticado"; controller GET y POST → 401 sin invocar el caso de uso |
| RN-01 convenio (PAG-05 e inexistente) | Dominio y caso de uso (`PAGADORA_SIN_CONVENIO`, mensaje exacto, sin escrituras) |
| RN-02 rangos de monto y plazo | `ParametrosLibranzaTest` (0, -1, 999.999, 1.000.000, 80.000.000, 80.000.001; plazo 11, 12, 72, 73); controller `monto: 900000` → 400 `campo: monto` |
| RN-04 C sin antigüedad | ASO-0005 → `SEGMENTO_NO_FINANCIABLE` (dominio y caso de uso) |
| RN-09 alerta 40 % | 40 % exacto sin advertencia, +1 peso con advertencia; ASO-0004 → 715.289, 2.800, 0.4219, `COMPROMISO_ALTO` |
| RN-12 documento existente | Caso de uso: `actualizar` con los datos nuevos y nunca `registrar` ni `siguienteAsociado` |
| T-01 handler | 400 `DatoInvalido`, 400 Bean Validation `asociado.salario_neto`, 400 JSON mal formado (`campo: cuerpo`), 422, 404, 409 sin mensaje técnico, 500 con detalle genérico "Error interno" |
| T-03 persistencia | Adaptadores devuelven dominio, vacío → `Mono` vacío consultando con la agencia, `isNew()` true al registrar y false al actualizar, entidad guardada con agencia, seguro y `radicada` en UTC |
| T-05 seguridad | Secreto de 31 bytes → `IllegalStateException`; JWT válido decodifica sub/agencia; sin agencia, otra firma o expirado → `BadJwtException`; `rol=ANALISTA` → `ROLE_ANALISTA`; `AnalistaAutenticado.obtener()` → `Analista("p.vargas","AG-07")`; sin contexto → `AuthenticationCredentialsNotFoundException` |
| Campo desconocido aceptado | `RadicarSolicitudRequestTest` (JsonMapper plano) y el cuerpo del controller con `campo_desconocido` |

## Verificación manual (R5)

Ya se recorrió con curl con la app y `pt-mysql` arriba (lo hizo el desarrollador; este agente no lo repitió): 201 del Anexo C (cuota total 724042), 422 `CAPACIDAD_INSUFICIENTE` sin escrituras, 400 con `errores`, 401 sin token y 403 con un rol distinto de ANALISTA. Ninguna respuesta de error traía stacktrace ni mensaje técnico.

Huecos que las pruebas unitarias no cubren (R5): la cadena real de `SecurityWebFilterChain` (401/403), el SQL de Flyway y las consultas R2DBC derivadas contra MySQL, la atomicidad de `ConsecutivoAdapter` y el rollback de `@Transactional`. Los tres primeros se verificaron con curl; la concurrencia de consecutivos queda como riesgo documentado.

T-06 (09:59): la verificación manual por curl de los 4 escenarios Gherkin (incluido el 404 idéntico de AG-07 sobre una de AG-12, contra MySQL real y con la cadena de seguridad real) la hizo el desarrollador al cerrar CRED-201 (BITACORA 09:52). El tester no la repitió: emitir el token requiere `JWT_SECRET` de `.env`, que este agente no lee, y no quedaba tiempo. La consulta R2DBC `buscarPorIdYAgencia` contra MySQL solo está cubierta por ese curl.

## Login `POST /auth/login` (ADR-018)

Resultado real de `cd prueba; .\gradlew.bat test` (2026-12-14): `BUILD SUCCESSFUL`, **139 pruebas, 0 fallidas, 0 errores, 0 omitidas** (91 previas + 48 del login; conteo de `build/test-results`).

| Clase de prueba (capa) | Pruebas |
|---|---|
| `domain.model.analista.AnalistaAcreditadoTest` (dominio) | 6 |
| `domain.model.analista.TokenAccesoTest` (dominio) | 8 |
| `domain.exception.CredencialesInvalidasExceptionTest` (dominio) | 3 |
| `application.usecase.autenticacion.IniciarSesionUseCaseTest` (caso de uso) | 3 |
| `infrastructure.drivenadapters.configuracion.CredencialesConfiguracionAdapterTest` (adaptador) | 7 |
| `infrastructure.security.JwtEmisorAdapterTest` (adaptador) | 5 |
| `infrastructure.entrypoints.web.autenticacion.AutenticacionControllerTest` (controller) | 10 |
| `infrastructure.entrypoints.web.autenticacion.dto.in.LoginRequestTest` (DTO) | 2 |
| `infrastructure.entrypoints.web.autenticacion.mapper.AutenticacionRestMapperTest` (mapper) | 2 |
| `infrastructure.entrypoints.web.error.AutenticacionExceptionHandlerTest` (handler) | 2 |
| **Total login** | **48** |

| Criterio | Prueba | Resultado |
|---|---|---|
| Invariantes de `AnalistaAcreditado` | analista o rol nulo → NPE con el nombre del campo; rol `""`, `" "`, `"\t"` → «El rol del analista no puede estar vacío» | OK |
| Invariantes de `TokenAcceso` | vigencia 1 y 28800 válidas; 0, -1 y `Long.MIN_VALUE` → «La vigencia del token debe ser positiva»; valor vacío o nulo rechazado | OK |
| Mensaje genérico del 401 | `CredencialesInvalidasException` da «Usuario o clave incorrectos» para usuario existente o no y conserva el usuario para el log | OK |
| Caso de uso | credenciales válidas → token y `emitir(acreditado)`; vacío → `CredencialesInvalidasException` y `never()` sobre `emitir`; error técnico del puerto se propaga sin emitir | OK |
| Usuarios de configuración | clave correcta → acreditado con agencia y rol configurados (también `AUDITOR`); clave mala → vacío; usuario inexistente → vacío y `matches(clave, hashFicticio)` sí se llama (tiempo constante); `matches` corre en `boundedElastic`; usuarios duplicados fallan al arrancar sin exponer el hash; el hash BCrypt de `application.yml` valida `demo1234` con el codificador real | OK |
| JWT emitido | con `Clock.fixed` y el decoder real de `JwtConfig`: `alg=HS256`, `sub`, `agencia`, `rol`, `iat` = reloj, `exp - iat = 8 h`, `expiraEnSegundos = 28800`; vigencia de 1 h → 3600; el token convierte a `ROLE_ANALISTA`; firmado con otro secreto → `BadJwtException`; secreto de 31 bytes → `IllegalStateException` | OK |
| Controller 200 | `access_token`, `token_type = Bearer`, `expires_in = 28800`; campo desconocido ignorado; usuario de 50 y clave de 72 caracteres aceptados (límite) | OK |
| Controller 400 | `{}` → `errores` de `usuario` y `clave` (2); usuario de 51, clave de 73 o usuario vacío → 400 con el campo; JSON mal formado → `campo: cuerpo`; nunca se llama al caso de uso | OK |
| Controller 401 y 500 | credenciales inválidas → 401 `application/problem+json`, título «No autenticado», detalle «Usuario o clave incorrectos», sin el usuario en el cuerpo, aunque `GlobalExceptionHandler` se registre primero (gana `@Order`); error inesperado → 500 «Error interno» sin traza | OK |
| DTO y mapper | `LoginRequest.toString()` = `LoginRequest[usuario=l.rendon, clave=****]`; `JsonMapper` plano ignora campos desconocidos; `aResponse` campo a campo y JSON en snake_case | OK |
| Handler | 401 «No autenticado»; el log WARN lleva el usuario y reemplaza `\r\n` por `_` (sin inyección de líneas) | OK |

Verificación manual: la hizo el desarrollador en el puerto 8090 (ADR-018): 200 con token usable en `GET /solicitudes`, 403 con `x.auditor`, 401 idéntico para clave mala y usuario inexistente, 400 con `errores`. No se repitió: las pruebas unitarias no encontraron nada que solo se vea en ejecución. Hueco (R5): que `POST /auth/login` sea público en la `SecurityWebFilterChain` real y que el binding de `seguridad.usuarios` desde el YAML funcione solo se comprobó con ese curl.
