# Plan: servicio de reembolsos (DS-BE-20261119-a8nv)

Inicio 19:37 y límite 21:37 (120 min del enunciado). El plan queda listo hacia las 19:50, así que quedan **~107 min: ~85 de desarrollo y pruebas y ~20 de documentación y entrega**.
Prioridad del enunciado: Parte 1 → Parte 2 → Parte 3. Lo opcional va marcado **(si sobra tiempo)**.

## 1. Diseño

### 1.1 Agregados
| Agregado | Contenido | Por qué es un agregado |
|---|---|---|
| `asegurado` | Asegurado, Plan, Vigencia, PeriodoVigencia, Documento, Cuenta | Es el dueño del **saldo de deducible**: la frontera de consistencia que hay que bloquear |
| `tarifa` | Tarifa, TipoServicio | Catálogo de solo lectura |
| `reembolso` | Reembolso, Cufe, Diagnostico, Liquidacion, Pago, reglas de radicación | Ciclo de vida de la solicitud y del pago |
| `pago` | Transferencia, TransferenciaConsultada, ResultadoEnvio, gateway del banco | Puerto hacia el sistema externo (sin tabla propia) |
| `usuario` | Usuario, Rol | Identidad simulada de `X-Usuario` y reglas de acceso |

### 1.2 Modelo de dominio rico (solo `java.*`, sin setters, invariantes en la fábrica)
**`Plan`** es un enum con datos y sin `switch`: `ESENCIAL(400000, 20 %, {CONSULTA_ESPECIALISTA, LABORATORIO, IMAGENOLOGIA})` y `PLUS(200000, 10 %, + TERAPIA)`.
- `cubre(TipoServicio)` → RN-04.
- `deducibleAnual()` y `porcentajeCoaseguro()`.

**`Vigencia(inicio, fin)`** (record):
- `contiene(fecha)` incluye los dos extremos.
- `anterior()` devuelve `[inicio−1 año, inicio−1 día]`.
- Invariante: inicio ≤ fin, si no lanza `IllegalArgumentException`.

**`PeriodoVigencia`**: enum `ACTUAL` / `ANTERIOR`.

**`Documento(tipo, numero)`** y **`Cuenta(tipo, numero)`** (records):
- `enmascarado()` devuelve `"******" + últimos 4`.
- `toString()` enmascarado, para que nunca lleguen a los logs completos.

**`Asegurado`** (codigo, documento, nombre, poliza, plan, vigencia, estado, deducibleConsumido, `Optional` deducibleConsumidoAnterior, cuenta):

| Método | Regla | Qué hace |
|---|---|---|
| `periodoDe(fechaServicio): Optional<PeriodoVigencia>` | RN-03 | ACTUAL si la fecha cae en la vigencia; ANTERIOR si hay renovación y cae en `vigencia.anterior()`; vacío si no cae en ninguna |
| `saldoDeducible(periodo)` | RN-07 | anual − consumido del período |
| `liquidar(periodo, valorReconocido): LiquidacionAsegurado` | RN-07, RN-08, RN-09 | Devuelve la `Liquidacion` y una **copia** del asegurado con el consumido sumado. Si el consumido superara el anual, lanza `ReglaNegocioException("DEDUCIBLE_EXCEDIDO")` (última defensa) |
| `cubre(tipoServicio)` | RN-04 | Delega en el plan |

**`Tarifa(cups, descripcion, tipoServicio, tarifaUnidad)`**:
- `valorMaximo(cantidad) = tarifaUnidad × cantidad`.
- Invariante: tarifa > 0.

**`Liquidacion`** (record: valorReconocido, deducibleAplicado, coaseguro, valorAPagar):
- Fábrica `calcular(reconocido, saldo, porcentaje)`: deducible = min(reconocido, saldo); coaseguro = HALF_UP((reconocido − deducible) × %); a pagar = reconocido − deducible − coaseguro.
- `requierePago()` devuelve true si a pagar > 0.
- `cero()` crea la liquidación de un negado.
- Invariante: ningún valor es negativo.

**`Cufe`** (record):
- La fábrica valida hexadecimal de 16 a 96 caracteres y lo **normaliza a minúsculas** (RN-01).
- `toString` muestra solo los primeros 8 caracteres.

**`Diagnostico`** (record, CIE-10): `toString()` → `"***"` (RNF-05).

**`Dictamen`** (record: decision, motivo): resultado de una regla de radicación.

**Reglas de radicación como Strategy** (`domain/model/reembolso/reglas`): interfaz `ReglaRadicacion { Optional<Dictamen> evaluar(ContextoRadicacion ctx); }`. `ContextoRadicacion` lleva la solicitud, el asegurado, `Optional<Tarifa>` y la fecha de radicación. Implementaciones, en orden:

| Regla | RN | Resultado |
|---|---|---|
| `ReglaPlazo` | RN-02 | `ChronoUnit.DAYS.between(servicio, radicacion) > 90` → negado / `fuera_de_plazo` |
| `ReglaVigencia` | RN-03 | `periodoDe` vacío → negado / `fuera_de_vigencia` |
| `ReglaTarifa` | RN-05 | tarifa vacía → en_revision / `cups_sin_tarifa` |
| `ReglaCoberturaPlan` | RN-04 | `!cubre` → negado / `servicio_no_cubierto` |

`EvaluadorRadicacion` (clase de dominio, `List<ReglaRadicacion>` inmutable) aplica las reglas en orden y devuelve el **primer** dictamen, o `Optional.empty()` si el reembolso es aprobable. Cada regla tiene complejidad 1 o 2. Agregar una regla es agregar una clase.

**`Reembolso`**, agregado raíz. Campos: id Long (null antes de insertar), asegurado, idempotencyKey, cufe, nitPrestador, cups, cantidad, diagnostico, fechaServicio, fechaFactura, fechaRadicacion, valorPagado, decision, motivo, liquidacion (`Optional`), estado, pago (`Pago`: enviado bool, idTransferencia, motivoRechazo) y version.

| Método | Regla | Resultado o excepción |
|---|---|---|
| `static radicar(SolicitudRadicacion, fechaRadicacion)` | — | Reembolso nuevo, sin decisión. `Objects.requireNonNull` en cada campo; `cantidad > 0` y `valorPagado > 0`, si no `ReglaNegocioException` |
| `aprobar(Liquidacion)` | RN-09, RN-10 | decision `aprobado`, motivo `cubierto`, estado `pago_en_proceso` o `cerrado_sin_pago` |
| `negar(motivo)` | RN-02, RN-03, RN-04 | `negado`, `Liquidacion.cero()` |
| `enviarARevision(motivo)` | RN-05 | `en_revision`, sin liquidación |
| `aplicarDictamen(Dictamen)` | — | Delega en `negar` o `enviarARevision` |
| `resolverRevision(ResolucionRevision, Function<BigDecimal, Liquidacion> liquidador)` | RN-13 | Si estado ≠ `en_revision`: `ConflictoException("REEMBOLSO_NO_EN_REVISION")`. Aprobar con valor nulo o mayor que valorPagado: `ReglaNegocioException("VALOR_RECONOCIDO_INVALIDO")`. Aprobar llama a `aprobar(liquidador.apply(valor))` (el motivo es el texto del auditor); negar llama a `negar(motivo)` |
| `marcarEnviado(idTransferencia)` | RN-15 | Solo si `pago_en_proceso`; si no, `ConflictoException` |
| `conciliar(TransferenciaConsultada)` | RN-17 | `exitosa` → `pagado`; `rechazada` → `pago_rechazado` + motivo; `en_proceso` → sin cambio |
| `rechazarPago(motivo)` | S-13 | `pago_rechazado` |
| `referenciaCliente()` | RN-15 | `"RE" + id` (≤ 20, alfanumérica) |
| `codigo()` | — | `"RE-" + id` |
| `perteneceA(codigoAsegurado)` | RN-11 | — |
| `esMismaFactura(Cufe)` | RN-14 | Compara el CUFE de la solicitud con el guardado |

El estado solo cambia con estos métodos, que devuelven una copia nueva (record con *withers* privados).

**`Usuario(Rol, codigo)`**:

| Método | Regla | Excepción si falla |
|---|---|---|
| `exigirAseguradoPropio(codigoAsegurado)` | RN-11 | `AccesoDenegadoException` |
| `exigirAuditor()` | RN-11 | `AccesoDenegadoException` |
| `exigirPuedeConsultar(reembolso)` | RN-11 | Rol desconocido: `AccesoDenegadoException`. Asegurado no dueño: `NoEncontradoException` (S-09) |
| `puedeVerDiagnostico(reembolso)` | RN-12 | — (auditor, o asegurado dueño) |

La fábrica `Usuario.desdeEncabezado(String)` lanza `NoAutenticadoException` si el valor es nulo, mal formado o con un rol desconocido.

### 1.3 Excepciones de negocio (`domain/exception`)
| Excepción | Código de negocio | HTTP | Cuándo |
|---|---|---|---|
| `NegocioException` (base abstracta, `codigo()`) | — | — | — |
| `NoEncontradoException` | `ASEGURADO_NO_ENCONTRADO`, `REEMBOLSO_NO_ENCONTRADO` | 404 | Asegurado o reembolso inexistente, o reembolso ajeno |
| `ReglaNegocioException` | `VALOR_RECONOCIDO_INVALIDO`, `DEDUCIBLE_EXCEDIDO` | 422 | Regla violada (las negaciones **no** son excepción: son una decisión 201) |
| `ConflictoException` | `IDEMPOTENCY_KEY_REUTILIZADA`, `REEMBOLSO_NO_EN_REVISION` | 409 | Estado o clave en conflicto |
| `FacturaRepetidaException extends ConflictoException` | `FACTURA_REPETIDA` + `reembolsoExistente` | 409 | RN-01; el ProblemDetail lleva `reembolso_existente` |
| `NoAutenticadoException` | `NO_AUTENTICADO` | 401 | Sin `X-Usuario` o mal formado |
| `AccesoDenegadoException` | `ACCESO_DENEGADO` | 403 | Rol o asegurado no autorizado |

Errores técnicos en `TecnicoExceptionHandler`:
- `WebExchangeBindException` y `ServerWebInputException` (incluye el header `Idempotency-Key` faltante) → 400.
- `DuplicateKeyException` y `OptimisticLockingFailureException` → 409.
- `Exception` → 500 "Error interno".

Los handlers se dividen en `NegocioExceptionHandler` y `TecnicoExceptionHandler` (≤ 10 métodos cada uno). Logs:
- `WARN` con el código, nunca con el cuerpo.
- `ERROR` con stacktrace solo en el log.

### 1.4 Tablas y migraciones Flyway (`prueba/src/main/resources/db/migration`)
**V1__crear_tablas.sql**, con InnoDB y utf8mb4.
```
asegurado(asegurado VARCHAR(10) PK, tipo_documento VARCHAR(3), numero_documento VARCHAR(20), nombre VARCHAR(120),
          poliza VARCHAR(20), plan VARCHAR(10) CHECK IN('esencial','plus'), inicio_vigencia DATE, fin_vigencia DATE,
          estado VARCHAR(10), deducible_consumido DECIMAL(14,0) NOT NULL, deducible_consumido_anterior DECIMAL(14,0) NULL,
          tipo_cuenta VARCHAR(10), numero_cuenta VARCHAR(20),
          CHECK (deducible_consumido >= 0 AND deducible_consumido <= CASE plan WHEN 'esencial' THEN 400000 ELSE 200000 END),
          CHECK (deducible_consumido_anterior IS NULL OR deducible_consumido_anterior <= CASE plan WHEN 'esencial' THEN 400000 ELSE 200000 END))
tarifa(cups VARCHAR(10) PK, descripcion VARCHAR(120), tipo_servicio VARCHAR(30), tarifa_unidad DECIMAL(14,0) CHECK > 0)
reembolso(id BIGINT AUTO_INCREMENT PK, asegurado VARCHAR(10) FK→asegurado, idempotency_key VARCHAR(100) NOT NULL,
          cufe VARCHAR(96) NOT NULL CHECK (cufe = LOWER(cufe)), nit_prestador VARCHAR(15), cups VARCHAR(10) (sin FK: puede no estar en el tarifario),
          cantidad INT CHECK > 0, diagnostico VARCHAR(10), fecha_servicio DATE, fecha_factura DATE, fecha_radicacion DATE,
          valor_pagado DECIMAL(14,0), decision VARCHAR(12), motivo VARCHAR(200),
          valor_reconocido, deducible_aplicado, coaseguro, valor_a_pagar DECIMAL(14,0) NULL,
          estado VARCHAR(20), pago_enviado BOOLEAN NOT NULL DEFAULT FALSE, id_transferencia VARCHAR(40) NULL, motivo_pago VARCHAR(40) NULL,
          version BIGINT NOT NULL, creado_en, actualizado_en TIMESTAMP,
          UNIQUE uk_reembolso_cufe(cufe), UNIQUE uk_reembolso_idem(asegurado, idempotency_key),
          INDEX idx_reembolso_estado(estado, id)) AUTO_INCREMENT = 7101
```
**V2__datos_iniciales.sql** carga los 6 asegurados con los valores **iniciales** de 4.1 y las 6 tarifas.

**V3__reembolsos_de_ejemplo.sql** inserta RE-7101…RE-7108 con `id` explícito y los resultados del oráculo (ANALISIS §4.1), con `idempotency_key = 'carga-inicial-RE-71xx'`. Después actualiza el deducible: `R-201 → 400000`, `R-205 → 400000` (S-10). El siguiente id es 7109.

**Concurrencia (ADR-009):**
- En la radicación y en la revisión, `SELECT … FROM asegurado WHERE asegurado = :id FOR UPDATE` dentro de la transacción del caso de uso. Las facturas del mismo asegurado enviadas en paralelo se **serializan**, mientras que asegurados distintos no se bloquean entre sí.
- Respaldos: `UNIQUE(cufe)`, `UNIQUE(asegurado, idempotency_key)` y el CHECK del deducible.
- `@Version` en `reembolso` para la revisión concurrente y el procesador de pagos.
- `DuplicateKeyException` responde 409.

**Armado:** sin relaciones. El GET lee `reembolso` por PK y `asegurado` por PK, y el caso de uso combina las dos lecturas con `zipWith`.

**Ids:** `id` AUTO_INCREMENT y en la API `"RE-" + id` (ADR-016). El `RestMapper` parsea `RE-(\d+)`; un formato inválido responde 404.

**Pool:** `spring.r2dbc.pool.max-size=10` (10 pods × 10 = 100 ≤ límite; ver INCIDENTE).

### 1.5 Contrato API (JSON en snake_case con `@JsonProperty`; errores en `ProblemDetail`)
| Método y ruta | Entrada | Salida | Códigos |
|---|---|---|---|
| `POST /reembolsos` | Headers `X-Usuario`, `Idempotency-Key` (1–100 caracteres). Body `RadicarReembolsoRequest` | `ReembolsoResponse` | **201** + `Location: /reembolsos/RE-7109` (nuevo, también si queda negado o en revisión) · **200** reenvío con la misma clave · 400 · 401 · 403 · 404 asegurado · 409 factura repetida (`reembolso_existente`) o clave reutilizada · 500 |
| `GET /reembolsos/{reembolso}` | Header `X-Usuario` | `DetalleReembolsoResponse` | 200 · 401 · 403 · 404 (inexistente, ajeno o id mal formado) |
| `POST /reembolsos/{reembolso}/revision` | Header `X-Usuario`. Body `ResolverRevisionRequest` | `ReembolsoResponse` | 200 · 400 · 401 · 403 · 404 · 409 no está en revisión o versión · 422 valor > pagado o falta al aprobar |

**`RadicarReembolsoRequest`** (`dto/in`, record, `@JsonIgnoreProperties(ignoreUnknown = true)`, `toString` sin diagnóstico):

| Campo | Validación |
|---|---|
| `asegurado` | `@NotBlank @Pattern("^R-\\d{1,9}$")` |
| `cufe` | `@NotBlank @Pattern("^[0-9a-fA-F]{16,96}$")` |
| `nit_prestador` | `@NotBlank @Pattern("^\\d{9}-\\d$")` |
| `cups` | `@NotBlank @Pattern("^\\d{6}$")` |
| `cantidad` | `@NotNull @Positive @Max(100)` |
| `diagnostico` | `@NotBlank @Pattern("^[A-Z]\\d{2}(\\.[0-9A-Z]{1,4})?$")` |
| `fecha_servicio`, `fecha_factura` | `@NotNull @PastOrPresent` |
| `valor_pagado` | `@NotNull @Positive @Digits(integer = 12, fraction = 0)` |

**`ResolverRevisionRequest`**:
- `decision`: `@NotBlank @Pattern("^(aprobar|negar)$")`.
- `valor_reconocido`: `@Positive @Digits(12, 0)`, opcional; el dominio lo exige al aprobar y responde 422 si falta.
- `motivo`: `@NotBlank @Size(max = 200)`.

**`ReembolsoResponse`** (`dto/out`): `reembolso, decision, motivo, valor_reconocido, deducible_aplicado, coaseguro, valor_a_pagar, estado`. Estos son los campos literales del enunciado.

**`DetalleReembolsoResponse`** (`@JsonInclude(NON_NULL)`):
- `reembolso, asegurado, documento` (enmascarado), `cufe, nit_prestador, cups, cantidad`, `diagnostico` (solo auditor o dueño), `fecha_servicio, fecha_factura, fecha_radicacion, valor_pagado, decision, motivo, estado`.
- `liquidacion {valor_reconocido, deducible_aplicado, coaseguro, valor_a_pagar}`.
- `pago {referencia_cliente, id_transferencia, cuenta_destino` (enmascarada), `tipo_cuenta, motivo_rechazo}`.

**Banco Cordillera (cliente, ADR-014):**
- `POST {banco.url}/pagos/v2/transferencias` con `Idempotency-Key: <referencia>` y body `{referencia_cliente, cuenta_destino, tipo_cuenta, documento_titular, valor}`. Respuestas: 202 `{id_transferencia, estado}` o 422 `{motivo}`.
- `GET {banco.url}/pagos/v2/transferencias?referencia_cliente=` → 200 `[{id_transferencia, referencia_cliente, estado, motivo}]`.
- Timeout de 10 s. Un 503, 429, timeout o error de conexión se convierte en `PasarelaNoDisponibleException` (dominio `pago`).

### 1.6 Paquetes (`com.ias.prueba`)
```
domain/model/asegurado/{Asegurado, Plan, Vigencia, PeriodoVigencia, Documento, Cuenta, LiquidacionAsegurado}
domain/model/asegurado/gateways/AseguradoRepository        buscar(codigo), buscarParaActualizar(codigo) [FOR UPDATE], actualizarDeducible(asegurado)
domain/model/tarifa/{Tarifa, TipoServicio}   gateways/TarifaRepository   buscarPorCups(cups)
domain/model/reembolso/{Reembolso, SolicitudRadicacion, Cufe, Diagnostico, Decision, EstadoReembolso, Liquidacion, Dictamen, Pago, ResolucionRevision}
domain/model/reembolso/reglas/{ReglaRadicacion, ContextoRadicacion, ReglaPlazo, ReglaVigencia, ReglaTarifa, ReglaCoberturaPlan, EvaluadorRadicacion}
domain/model/reembolso/gateways/ReembolsoRepository         guardar, buscarPorId, buscarPorCufe, buscarPorIdempotencia(asegurado,key), buscarPagosPendientes(limite)
domain/model/pago/{Transferencia, TransferenciaConsultada, ResultadoEnvio, PasarelaNoDisponibleException}   gateways/BancoPagosGateway   enviar(Transferencia): Mono<ResultadoEnvio>, consultar(referencia): Flux<TransferenciaConsultada>
domain/model/usuario/{Usuario, Rol}
domain/exception/{NegocioException, NoEncontradoException, ReglaNegocioException, ConflictoException, FacturaRepetidaException, NoAutenticadoException, AccesoDenegadoException}
application/usecase/reembolso/{RadicarReembolsoUseCase, ConsultarReembolsoUseCase, ResolverRevisionUseCase, DetalleReembolso (record de lectura: reembolso + asegurado + verDiagnostico)}
application/usecase/pago/ProcesarPagosPendientesUseCase
infrastructure/entrypoints/web/reembolso/{ReembolsoController, dto/in/{RadicarReembolsoRequest, ResolverRevisionRequest}, dto/out/{ReembolsoResponse, DetalleReembolsoResponse}, mapper/ReembolsoRestMapper}
infrastructure/entrypoints/web/error/{NegocioExceptionHandler, TecnicoExceptionHandler}
infrastructure/entrypoints/scheduler/ProcesadorPagosScheduler
infrastructure/security/UsuarioHeaderMapper      (X-Usuario → Usuario; autenticación simulada, sin Spring Security)
infrastructure/drivenadapters/r2dbc/{asegurado,tarifa,reembolso}/{XxxEntity, XxxR2dbcRepository, mapper/XxxPersistenceMapper, XxxPersistenceAdapter}
infrastructure/drivenadapters/bancocordillera/{BancoCordilleraHttpAdapter, BancoCordilleraSimuladoAdapter, dto/*, BancoCordilleraProperties}
infrastructure/config/{ClockConfig, ReglasRadicacionConfig, BancoConfig}
```

### 1.7 Autenticación
El enunciado define **autenticación simulada** con `X-Usuario: rol:codigo` y excluye endpoints extra y proveedores reales. Por eso **no** se implementa `POST /auth/login` ni JWT. Es una desviación consciente de la preferencia de CLAUDE.md (ADR-004).
- `spring-boot-starter-security`, `…-oauth2-authorization-server` y sus starters de test **salen de `build.gradle`**.
- La identidad se parsea en el controller (`@RequestHeader(name = "X-Usuario", required = false)` → `UsuarioHeaderMapper`), y la autorización vive en el dominio (`Usuario`).

## 2. Tareas
Leyenda de capas: **D** dominio · **A** aplicación · **W** web · **P** persistencia · **I** integración · **C** configuración.

### [x] T-01 Esqueleto, errores e identidad (10 min) · RNF-05, RN-11
- **C**:
  - `build.gradle`:
    - quitar security, oauth2-authorization-server y sus `-test`;
    - agregar `org.springdoc:springdoc-openapi-starter-webflux-ui` (3.0.x, compatible con Boot 4; si no resuelve, quitarlo y anotarlo);
    - verificar que `reactor-test` llegue por `spring-boot-starter-webflux-test`.
  - `application.yml` (reemplaza `application.properties`):
    - `spring.r2dbc` (`r2dbc:mysql://localhost:3306/app`, `${DB_USER:app}`/`${DB_PASSWORD:app}`, `pool.max-size: 10`);
    - `spring.flyway.url` por JDBC;
    - `server.error.include-stacktrace: never`;
    - actuator solo con `health` e `info`;
    - `banco.modo: simulado`, `banco.url`, `banco.timeout: 10s`, `banco.intervalo: 10s`, `banco.lote: 20`, `banco.pausa-entre-pagos: 400ms`.
  - `ClockConfig` (`Clock.system(ZoneId.of("America/Bogota"))`) y `@EnableScheduling`.
  - Borrar `PruebaApplicationTests` (es `@SpringBootTest`, ADR-001).
- **D**: `domain/exception/*` (tabla 1.3); `Usuario`, `Rol` con `desdeEncabezado`.
- **W**: `NegocioExceptionHandler`, `TecnicoExceptionHandler`; `infrastructure/security/UsuarioHeaderMapper`.
- Criterios:
  - Dado `X-Usuario: asegurado:R-201`, cuando se parsea, entonces `Usuario(ASEGURADO, "R-201")`.
  - Dado `null`, `"R-201"` o `"admin:X"`, cuando se parsea, entonces `NoAutenticadoException` → 401.
  - Dado `FacturaRepetidaException("RE-7103")`, cuando la maneja el handler, entonces 409 con `reembolso_existente = "RE-7103"`.
  - Dada una excepción inesperada, cuando se maneja, entonces 500 "Error interno" sin stacktrace.
- Verificación: `.\gradlew.bat compileJava` en verde.

### [x] T-02 Migraciones y carga de 4.1 (6 min) · RF-04
- **P**: `V1__crear_tablas.sql`, `V2__datos_iniciales.sql`, `V3__reembolsos_de_ejemplo.sql` (sección 1.4, con valores exactos del oráculo).
- Criterios:
  - Dada la BD vacía, cuando arranca la app, entonces `flyway_schema_history` tiene V1–V3 y `SELECT deducible_consumido FROM asegurado WHERE asegurado='R-201'` = 400000.
  - Dado un INSERT con `cufe` en mayúsculas, entonces el CHECK lo rechaza.
- Verificación manual: `docker exec pt-mysql mysql -uapp -papp app -e "SELECT id,estado,valor_a_pagar FROM reembolso"`.

### [x] T-03 Dominio de radicación y liquidación (15 min) · RN-02…RN-10, RN-12
- **D**: `Plan`, `Vigencia`, `PeriodoVigencia`, `Documento`, `Cuenta`, `Asegurado`, `LiquidacionAsegurado`, `Tarifa`, `TipoServicio`, `Cufe`, `Diagnostico`, `Liquidacion`, `Dictamen`, `Decision`, `EstadoReembolso`, `Pago`, `SolicitudRadicacion`, `Reembolso`, las reglas (`reglas/*`) y `EvaluadorRadicacion`. **Strategy** en las reglas.
- **C**: `ReglasRadicacionConfig` registra el `EvaluadorRadicacion` como bean con la lista en orden.
- Criterios (el tester los convierte en pruebas de dominio; `@ParameterizedTest` con las 8 filas del oráculo, ANALISIS §4.1):
  - Dado R-205 (esencial, consumido 380.000) y RE-7101 radicado el 2026-10-02, cuando se evalúa y liquida, entonces aprobado / 140.000 / 20.000 / 24.000 / 96.000 / `pago_en_proceso`.
  - Dado R-201 con consumido 150.000, cuando se radican RE-7102 y luego RE-7103, entonces RE-7102 queda en 180.000 / 180.000 / 0 / 0 / `cerrado_sin_pago`, RE-7103 en 950.000 / 70.000 / 176.000 / 704.000, y el consumido final es 400.000.
  - Dado RE-7105 (servicio en la vigencia anterior de R-202), cuando se liquida, entonces deducible 0 y a pagar 198.000 (no 18.000).
  - Dado RE-7106 (94 días), entonces negado / `fuera_de_plazo`. Bordes: 90 días pasa, 91 se niega.
  - Dado RE-7107 (CUPS 871121), entonces `en_revision` / `cups_sin_tarifa` sin liquidación.
  - Dado RE-7108 (terapia con esencial), entonces negado / `servicio_no_cubierto`.
  - Dado R-203 sin vigencia anterior y servicio 2026-06-10, entonces negado / `fuera_de_vigencia`.
  - Dado un consumido que superaría el anual, cuando `liquidar`, entonces nunca lo supera: el deducible se limita al saldo (pruebas de borde: saldo 0 y saldo exacto).
  - Dado `Cufe.de("B7E05C19D4A28F60")`, entonces es igual a `Cufe.de("b7e05c19d4a28f60")`.
  - Dado `Documento("CC","1036654128")`, entonces `enmascarado()` = `"******4128"` y `toString` no contiene el número.
  - Dado coaseguro con decimales (base 123.457 × 10 % = 12.345,7), entonces 12.346 (HALF_UP).

### [x] T-04 Radicar de punta a punta: POST /reembolsos (15 min) · RF-01, RF-05, RN-01, RN-11, RN-14
- **D**: puertos `AseguradoRepository`, `TarifaRepository`, `ReembolsoRepository`.
- **A**: `RadicarReembolsoUseCase.ejecutar(Usuario, SolicitudRadicacion, idempotencyKey): Mono<ResultadoRadicacion(reembolso, nuevo: boolean)>`, `@Transactional`. Pasos privados:
  1. `usuario.exigirAseguradoPropio`;
  2. `asegurados.buscarParaActualizar` (FOR UPDATE), vacío → 404;
  3. `reembolsos.buscarPorIdempotencia`: si existe, misma factura → `nuevo = false`; otra → 409;
  4. `reembolsos.buscarPorCufe` → `FacturaRepetidaException`;
  5. `tarifas.buscarPorCups` (vacío → `Optional.empty()`);
  6. `evaluador.evaluar` → `aplicarDictamen`, o bien `asegurado.liquidar` + `aprobar` + `actualizarDeducible`;
  7. `reembolsos.guardar`.

  `onErrorMap(DuplicateKeyException…)` **no** va aquí (sería infraestructura): el adaptador traduce `DuplicateKeyException` sobre `uk_reembolso_cufe` a `FacturaRepetidaException` buscando el existente. Si no alcanza, el handler responde 409 genérico. Log INFO `reembolso={} decision={} estado={}`, sin datos sensibles.
- **W**: `ReembolsoController.radicar` (`@RequestHeader X-Usuario` y `Idempotency-Key` con `@Size(max = 100)`); `RadicarReembolsoRequest`, `ReembolsoResponse`, `ReembolsoRestMapper` (`aSolicitud`, `aResponse`, `aCodigo`/`aId`). 201 + Location si `nuevo`, si no 200.
- **P**:
  - `AseguradoEntity`, `AseguradoR2dbcRepository` (`@Query … FOR UPDATE`, `@Modifying @Query UPDATE asegurado SET deducible_consumido=:c, deducible_consumido_anterior=:a WHERE asegurado=:id`), `AseguradoPersistenceMapper`, `AseguradoPersistenceAdapter`.
  - `TarifaEntity`, `TarifaR2dbcRepository`, `TarifaPersistenceMapper`, `TarifaPersistenceAdapter`.
  - `ReembolsoEntity` (`@Version`), `ReembolsoR2dbcRepository` (`findByCufe`, `findByAseguradoAndIdempotencyKey`), `ReembolsoPersistenceMapper`, `ReembolsoPersistenceAdapter`.
- Criterios:
  - Dado R-201 sin reembolsos y una solicitud igual a RE-7103, cuando se radica, entonces 201, `Location` `/reembolsos/RE-…` y el cuerpo del oráculo.
  - Dado RE-7103 ya guardado, cuando R-201 radica `B7E05C19D4A28F60` con otra clave, entonces `FacturaRepetidaException("RE-7103")`, sin `guardar` ni `actualizarDeducible` (`verify(never())`).
  - Dada la misma Idempotency-Key y el mismo CUFE, entonces 200 con el reembolso existente y sin `guardar`.
  - Dada la misma clave y otro CUFE, entonces 409 `IDEMPOTENCY_KEY_REUTILIZADA`.
  - Dado `X-Usuario: asegurado:R-202` con body R-201, entonces 403 sin tocar repositorios.
  - Dado un asegurado inexistente, entonces 404.
  - Dado un body con `cantidad: 0` o un `cufe` inválido, cuando se llama al controller, entonces 400 con `errores[].campo`.
  - Dado que falta `Idempotency-Key`, entonces 400.
  - Dado un aprobado, entonces se llama `actualizarDeducible` con el consumido sumado. Dado un negado, no se llama.
- Verificación: `bootRun` + curl con `asegurado:R-206` (CUPS 890202, servicio 2026-12-01, valor 200.000), que da aprobado 180.000 / 180.000 / 0 / 0 / `cerrado_sin_pago`.

**→ Fin de la Parte 1 (meta ~20:40): registrar la hora en DECISIONES.**

### [x] T-05 Consultar: GET /reembolsos/{reembolso} (8 min) · RF-02, RF-09, RN-11, RN-12
- **A**: `ConsultarReembolsoUseCase.ejecutar(Usuario, id): Mono<DetalleReembolso>`, `@Transactional(readOnly = true)`: buscar (404) → `usuario.exigirPuedeConsultar` → `asegurados.buscar` → `DetalleReembolso(reembolso, asegurado, usuario.puedeVerDiagnostico(reembolso))`.
- **W**: `ReembolsoController.consultar`, `DetalleReembolsoResponse`, método `aDetalle` en el mapper (usa `enmascarado()`).
- Criterios:
  - Dado RE-7102 y `operaciones:OP-02`, entonces 200 sin `diagnostico`, `documento "******4128"`, `cuenta_destino "******9031"`.
  - Dado `auditor:AM-07`, entonces `diagnostico "M54.5"`.
  - Dado el dueño `asegurado:R-201`, entonces ve el diagnóstico.
  - Dado `asegurado:R-202`, entonces 404.
  - Dado `RE-9999` o `XX-1`, entonces 404.
  - Sin `X-Usuario`, entonces 401.

### [x] T-06 Revisión del auditor: POST /reembolsos/{reembolso}/revision (8 min) · RF-03, RN-13
- **D**: `ResolucionRevision(decision, valorReconocido Optional, motivo)`, `Reembolso.resolverRevision`.
- **A**: `ResolverRevisionUseCase.ejecutar(Usuario, id, ResolucionRevision)`, `@Transactional`:
  1. `exigirAuditor`;
  2. buscar (404);
  3. `asegurados.buscarParaActualizar(reembolso.asegurado())`;
  4. `resolverRevision` con un liquidador que usa `asegurado.periodoDe(fechaServicio)` + `asegurado.liquidar`;
  5. guardar los dos (`@Version` → 409 si dos auditores chocan).
- **W**: `ReembolsoController.revisar`, `ResolverRevisionRequest`, mapper.
- Criterios: tabla de revisión de ANALISIS §4.1. Aprobar 150.000 da `cerrado_sin_pago` con consumido de R-206 en 150.000; negar da `negado`; 200.000 da 422; RE-7103 da 409; operaciones da 403; RE-9999 da 404; un body sin `motivo` da 400.

### [x] T-07 Pago resiliente y conciliación (13 min) · RF-07, RF-08, RN-15, RN-16, RN-17
- **D**: `pago/*` y `BancoPagosGateway`; métodos de `Reembolso`: `marcarEnviado`, `conciliar`, `rechazarPago`, `referenciaCliente`.
- **A**: `ProcesarPagosPendientesUseCase.ejecutar(): Mono<Long>` (cantidad procesada):
  - `reembolsos.buscarPagosPendientes(lote)` (estado `pago_en_proceso`, orden por `actualizado_en`), luego `.delayElements(pausa)` + `concatMap(this::procesar)`, que es secuencial y no supera ~4 req/s.
  - `procesar`: si `!pago.enviado`, llama `enviar`:
    - `ACEPTADA(id)` → `marcarEnviado(id)`;
    - `REFERENCIA_REPETIDA` → `marcarEnviado(null)`;
    - `DATOS_INVALIDOS` → `rechazarPago`.
  - Si ya está enviado, llama `consultar(referencia)` → `conciliar(primera)`.
  - `onErrorResume(PasarelaNoDisponibleException)` → deja el reembolso como está y log WARN con el código del reembolso. El siguiente ciclo reintenta con la **misma** referencia.
  - Cada reembolso se guarda por separado. **Nunca** se llama al banco dentro de una transacción de BD.
- **W/entrypoint**: `ProcesadorPagosScheduler` con `@Scheduled(fixedDelayString = "${banco.intervalo}")` que **devuelve `Mono<Void>`**: Spring 6.1+ se suscribe solo, sin `subscribe()` manual.
- **I**:
  - `BancoCordilleraHttpAdapter` (WebClient con `baseUrl`, timeout, `Idempotency-Key = referencia`; 202, 422 por motivo, y 5xx/429/timeout/conexión → `PasarelaNoDisponibleException`), con DTOs propios en `bancocordillera/dto`.
  - `BancoCordilleraSimuladoAdapter` en memoria (`ConcurrentHashMap` por referencia; rechaza referencias repetidas; el GET devuelve `exitosa`). El modo se elige con `BancoConfig` según `banco.modo` (`simulado` o `http`).
  - **(si sobra tiempo)**: el simulador con una tasa de 503 configurable.
- **P**: `ReembolsoR2dbcRepository.findPagosPendientes(limite)` con `@Query … WHERE estado='pago_en_proceso' ORDER BY actualizado_en LIMIT :limite` (usa `idx_reembolso_estado`).
- Criterios (prueba del caso de uso):
  - Dado RE-7103 `pago_en_proceso` no enviado y un banco que responde `ACEPTADA("T-1")`, entonces se guarda con `pago_enviado = true`.
  - Dado un banco que lanza `PasarelaNoDisponibleException`, entonces **no** se guarda y el flujo completa sin error.
  - Dado `REFERENCIA_REPETIDA`, entonces se marca enviado y **no** se reenvía.
  - Dado un enviado y un banco que consulta `exitosa`, entonces `pagado`; con `rechazada / cuenta_embargada`, `pago_rechazado` con motivo; con `en_proceso`, sin guardar.
  - Dado RE-7103, entonces la referencia enviada es `"RE7103"` y es la misma en dos intentos (`ArgumentCaptor`).
- **Prueba de contrato (la escribe el tester en `/probar T-07`)**: `BancoCordilleraHttpAdapterContratoTest` levanta un stub con `reactor.netty.http.server.HttpServer` en puerto 0, sin librerías nuevas. Verifica:
  - método, ruta `/pagos/v2/transferencias`, header `Idempotency-Key`, JSON con los 5 campos exactos en snake_case y `referencia_cliente` que cumple `^[A-Za-z0-9]{1,20}$`;
  - que se parsean 202, 422 `referencia_repetida`/`datos_invalidos`, la lista del GET con `estado` y `motivo`;
  - que 503 y un retardo mayor al timeout dan `PasarelaNoDisponibleException`.

### [x] T-08 Endurecimiento de logs y datos sensibles (3 min) · RNF-05
- Revisar que ningún log incluya el request, el diagnóstico, el documento ni la cuenta: `toString` enmascarados en `RadicarReembolsoRequest`, `Diagnostico`, `Documento`, `Cuenta` y en los DTOs del banco.
- Criterio: dado un `RadicarReembolsoRequest` con diagnóstico `M54.5`, entonces su `toString()` no contiene `M54.5`.

### [x] T-09 Medición del endpoint más exigido (7 min) · RF-13, RNF-01, RNF-02
- `prueba/src/test/java/com/ias/prueba/carga/MedicionRadicacion.java` es una clase `main`, no un test: así no corre con `test`. La ejecuta la tarea Gradle `medirRadicacion` (`JavaExec` sobre `sourceSets.test.runtimeClasspath`).
- Con la app arriba: **6 radicaciones/s durante 60 s** (360 peticiones, CUFE aleatorios, R-201…R-206 rotando, servicio 2026-12-01). Luego GET por id a 20/s durante 30 s.
- Imprime p50, p95, p99, máximo y errores; la salida se guarda en `docs/evidencia/medicion-radicacion.txt`.
- Criterio: POST con p95 < 3000 ms y GET con p95 < 300 ms. Si no se cumple, se documenta en RIESGOS.

### T-10 Documentación y entrega (20 min, documentador)
- **INCIDENTE.md puede empezar en paralelo desde T-03**: ANALISIS §10 ya tiene la línea de tiempo y la causa.
- README.md, DECISIONES.md (**plantilla de la sección 8 del enunciado**: Inicio 19:37 / Fin de la Parte 1 / Fin; Supuestos S-xx; D-xx a partir de los ADR; qué se probó y qué no), RIESGOS.md, GUIA-EXTENSION.md (GET /asegurados/{asegurado}/reembolsos paginado con `page`/`size` ≤ 100, índice `(asegurado, fecha_radicacion)` por migración V4, el mismo control de acceso y el enmascarado).
- `postman/reembolsos.postman_collection.json`: sin carpeta de login (ADR-004). Variables `baseUrl` y `usuario_*`; carpetas por endpoint con caso feliz y cada código de la tabla 1.5; el 201 guarda `reembolso`.

## 3. Orden y presupuesto
| Orden | Tarea | Min | Hora meta | Parte |
|---|---|---|---|---|
| 1 | T-01 Esqueleto | 10 | 20:00 | 1 |
| 2 | T-02 Migraciones | 6 | 20:06 | 1 |
| 3 | T-03 Dominio | 15 | 20:21 | 1 |
| 4 | T-04 Radicar | 15 | 20:36 | 1 |
| — | /probar T-01…T-04 | 8 | 20:44 | 1 → **fin de la Parte 1** |
| 5 | T-05 Consultar | 8 | 20:52 | 1/2 |
| 6 | T-06 Revisión | 8 | 21:00 | 1 |
| 7 | T-07 Pago + contrato | 13 | 21:13 | 2 |
| 8 | T-08 Logs | 3 | 21:16 | 2 |
| 9 | T-09 Medición (si sobra tiempo; si no, se mide solo el POST con 60 peticiones) | 5 | 21:20 | 3 |
| 10 | T-10 Documentación y entrega (INCIDENTE adelantado en paralelo) | 17 | 21:37 | 3 |

**Total: ~103 min de 107 disponibles.** El margen es mínimo: la revisión (`/revisar todo`) tiene que hacerse corta y en paralelo con la documentación.

**Recortes, en este orden, si a las 21:05 no ha terminado T-06:**
1. Simulador con fallos aleatorios.
2. Medir el GET.
3. Errores menos críticos de Postman.
4. Adaptador HTTP del banco (queda solo el simulado, sin prueba de contrato). Último recurso: es un entregable de la Parte 2.
