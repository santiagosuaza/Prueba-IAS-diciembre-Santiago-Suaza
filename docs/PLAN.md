# Plan: radicación de libranza (CRED-201 y CRED-203; CRED-202 recortada, solo back-end)

> Base: `docs/ANALISIS.md` (RF, RN y supuestos S-xx). Criterios obligatorios: `docs/CRITERIOS-REVISION.md`. Stack: ADR-003 (Gradle, WebFlux, R2DBC, MySQL 8.4, Flyway por JDBC).
> Ventana: **08:45 a 10:45** (120 min). Planificación de 08:45 a 09:00. Rutas `src/...` relativas a `prueba/`.

---

## 1. Diseño

### 1.1 Modelo de dominio (`domain/model`, solo `java.*`, sin setters)
Fecha de negocio = `LocalDate` en America/Bogota. Instantes = `Instant`. Dinero = pesos enteros (`long`), calculados con `BigDecimal` y redondeados de forma explícita (ADR-009).

| Tipo | Clase | Responsabilidad y métodos de negocio | RN | Invariantes / excepción |
|---|---|---|---|---|
| enum | `Segmento` (A, B, C) | `siguiente()`: A → B, B → C; C lanza la excepción | RN-04 | C.siguiente() → `ReglaNegocioException(SEGMENTO_NO_FINANCIABLE)` |
| record | `Pagadora(id, nombre, segmento, convenioVigente)` | `exigirConvenioVigente()`; `segmentoAplicable(mesesAntiguedad, antiguedadMinima)`: devuelve su segmento o `segmento.siguiente()` si los meses son menos que el mínimo | RN-01, RN-03, RN-04 | Sin convenio → `ReglaNegocioException(PAGADORA_SIN_CONVENIO)` |
| enum | `TipoDocumento` (CC, CE, PA), `TipoContrato` (INDEFINIDO, FIJO), `EstadoSolicitud` (VIGENTE, VENCIDA), `Advertencia` (COMPROMISO_ALTO), `CodigoRechazo` (CAPACIDAD_INSUFICIENTE, SEGMENTO_NO_FINANCIABLE, PAGADORA_SIN_CONVENIO), `TipoSeguro` (VIDA_DEUDOR) | Catálogos cerrados del contrato | — | — |
| record | `DocumentoIdentidad(tipo, numero)` | `enmascarado()`: X en todos los caracteres menos los 4 últimos | RN-13 | `requireNonNull`; número no vacío |
| record | `Contacto(celular, correo)` | `celularEnmascarado()`: `Optional<String>`, porque en la semilla viene `null` | RN-13 | Ambos anulables (S-11) |
| record | `DatosLaborales(pagadoraId, fechaIngreso, tipoContrato, salarioNeto, descuentosVigentes)` | `mesesCompletosAl(LocalDate fecha)` = `Period.between(...).toTotalMonths()` | RN-03 | salario > 0, descuentos ≥ 0, ingreso no posterior a la fecha |
| record | `AsociadoId(String valor)` | `de(long numero)` → `ASO-%04d`; valida el patrón `ASO-\d{4,}` | RN-14 | Formato inválido → `IllegalArgumentException` (no llega del cliente) |
| record | `SolicitudId(String valor)` | `de(LocalDate fecha, long numero)` → `SOL-%02d-%06d` (año a 2 dígitos) | RN-14 | ídem |
| clase final | `Asociado` (id, documento, nombres, contacto, datosLaborales) | `nuevo(...)`; `actualizarCon(DatosLaborales, Contacto)` devuelve una copia (identidad y nombres se conservan) | RN-12 | `requireNonNull` en todo menos el contacto |
| record | `Analista(usuario, agencia)` | Identidad tomada del token | RN-11 | No vacíos |
| record | `ParametrosLibranza(montoMinimo, montoMaximo, plazoMinimo, plazoMaximo, Map<Segmento,BigDecimal> tasas, antiguedadMinimaMeses, seguroVidaPorMil, limiteLegal, umbralAlerta, vigenciaDias, ZoneId zona)` | `validarMontoYPlazo(monto, plazo)`; `tasaPara(Segmento)` | RN-02 | Fuera de rango → `DatoInvalidoException("monto" \| "plazo_meses", motivo)` |
| clase final | `CuotaFrancesa` | `calcular(long monto, BigDecimal tasa, int plazo)`: fórmula del enunciado en `BigDecimal.pow(n)` exacto, división con `DECIMAL128` y redondeo final con `setScale(0, HALF_UP)` | RN-05 | — |
| record | `Seguro(TipoSeguro tipo, long valor)` | — | RN-06 | valor ≥ 0 |
| interfaz | `ReglaSeguro` (**Strategy**) | `Optional<Seguro> aplicar(SolicitudCredito)` | RN-06 | — |
| clase | `SeguroVidaDeudor implements ReglaSeguro` | Siempre aplica: `monto × porMil / 1000`, `HALF_UP` a entero | RN-06 | — |
| record | `SolicitudCredito(DatosLaborales datos, long monto, int plazo, LocalDate fecha)` | Entrada del cálculo | — | `requireNonNull` |
| record | `Compromiso(long comprometido, long salario)` | `valor()`: `BigDecimal` a 4 decimales, `HALF_UP`; `supera(BigDecimal limite)`: comparación exacta `comprometido > salario × limite` | RN-08, RN-09 | salario > 0 |
| record | `Oferta(segmento, tasa, cuotaCapitalInteres, List<Seguro> seguros, cuotaTotal, totalAPagar, compromiso, List<Advertencia> advertencias)` | `cuotaTotal = cuota + Σ seguros`; `totalAPagar = cuotaTotal × plazo` | RN-07 | Listas inmutables (`List.copyOf`) |
| clase final | `SimuladorLibranza` (servicio de dominio puro; recibe `ParametrosLibranza` y `List<ReglaSeguro>`) | `simular(SolicitudCredito, Pagadora)`: valida monto y plazo, exige convenio, obtiene el segmento, calcula la cuota, los seguros y el compromiso, y aplica `exigirCapacidad` y las advertencias (métodos privados ≤ 30 líneas) | RN-01 a RN-09, RN-16 | Compromiso > límite → `ReglaNegocioException(CAPACIDAD_INSUFICIENTE)`; > umbral → `COMPROMISO_ALTO` |
| clase final | `Solicitud` (raíz: id, asociado, analista, monto, plazo, oferta, radicada `Instant`, vence `LocalDate`) | `radicar(id, asociado, analista, monto, plazo, oferta, Instant ahora, ZoneId zona, int vigenciaDias)` calcula `vence = fecha(ahora, Bogotá) + 10`; `estadoAl(LocalDate hoy)` → VENCIDA si `hoy.isAfter(vence)`; `esVisiblePara(Analista)` → misma agencia | RN-10, RN-11 | `requireNonNull` |

Por qué hay Strategy solo en los seguros: el Anexo E anuncia otro seguro con reglas propias. Con `ReglaSeguro`, agregarlo es crear una clase y registrarla, sin tocar `SimuladorLibranza` (Open/Closed). El salto de segmento no necesita Strategy: es un enum de tres valores.

### 1.2 Excepciones de negocio (`domain/exception`) y códigos HTTP (sección 7 de los criterios)
| Excepción | Cuándo | HTTP | Cuerpo `ProblemDetail` |
|---|---|---|---|
| `NegocioException` (abstracta) | Base | — | — |
| `DatoInvalidoException(campo, motivo)` | RN-02 (rangos del Anexo A validados en el dominio a partir de la configuración) | 400 | `errores: [{campo, motivo}]` |
| `ReglaNegocioException(CodigoRechazo codigo, String detalle)` | RN-01, RN-04, RN-08 | 422 | `codigo`, `detalle` |
| `NoEncontradoException` | GET con un id inexistente, de otra agencia o mal formado | 404 | `detail: "Solicitud no encontrada"` (idéntico en los tres casos) |
| (técnicas, en el handler) `WebExchangeBindException`, `ServerWebInputException` | Bean Validation / JSON malformado | 400 | `errores: [{campo, motivo}]` con el campo en snake_case |
| `DuplicateKeyException` | Dos altas simultáneas del mismo documento (UNIQUE) | 409 | `detail: "La solicitud entró en conflicto, reintente"` |
| `Exception` | Inesperado | 500 | `detail: "Error interno"` (stacktrace solo en el log, nivel ERROR) |
| Spring Security | Sin token o token inválido / rol ≠ ANALISTA | 401 / 403 | Por defecto (S-18) |

No se crea `ConflictoException` porque ninguna regla de negocio la necesita: el 409 sale de la restricción `UNIQUE`.

### 1.3 Tablas y migraciones Flyway (`src/main/resources/db/migration`)
**V1__crear_tablas.sql** (InnoDB, utf8mb4):
- `asociado`: `id VARCHAR(12) PK` ('ASO-0001') · `tipo_documento VARCHAR(2) NOT NULL CHECK IN ('CC','CE','PA')` · `documento VARCHAR(20) NOT NULL` · `nombres VARCHAR(120) NOT NULL` · `celular VARCHAR(10) NULL` · `correo VARCHAR(120) NULL` · `pagadora_id VARCHAR(10) NOT NULL` · `fecha_ingreso DATE NOT NULL` · `tipo_contrato VARCHAR(10) NOT NULL CHECK IN ('INDEFINIDO','FIJO')` · `salario_neto BIGINT NOT NULL CHECK > 0` · `descuentos_vigentes BIGINT NOT NULL CHECK >= 0` · `creado_en`, `actualizado_en DATETIME(6)` · **`UNIQUE uk_asociado_documento (tipo_documento, documento)`**.
- `solicitud`: `id VARCHAR(16) PK` ('SOL-26-003989') · `asociado_id VARCHAR(12) NOT NULL FK → asociado(id)` (+ índice) · `agencia VARCHAR(10) NOT NULL` · `analista VARCHAR(60) NOT NULL` · `pagadora_id VARCHAR(10) NOT NULL` · `monto BIGINT` · `plazo_meses INT` · `segmento_aplicado CHAR(1)` · `tasa_mensual DECIMAL(6,4)` · `cuota_capital_interes BIGINT` · `seguro_vida_deudor BIGINT` · `cuota_total BIGINT` · `total_a_pagar BIGINT` · `compromiso DECIMAL(5,4)` · `advertencias VARCHAR(200) NOT NULL DEFAULT ''` (CSV) · `radicada DATETIME(6) NOT NULL` (UTC) · `vence DATE NOT NULL`. Todas `NOT NULL`. El estado **no** se guarda (S-07).
- `consecutivo_solicitud (numero BIGINT AUTO_INCREMENT PK, creado_en DATETIME(6) NOT NULL) AUTO_INCREMENT = 3990`.
- `consecutivo_asociado (…igual…) AUTO_INCREMENT = 6`.

**V2__semilla.sql**: los 5 asociados del Anexo B (`celular` y `correo` NULL) y las 3 solicitudes, con `radicada` convertida a UTC (p. ej. 08:47-05:00 → 13:47Z), `vence` = fecha en Bogotá + 10 (2026-11-30, 2026-12-11, 2026-12-11) y los valores calculados con `INSERT … SELECT` desde `asociado`: `ROUND(monto*t*POW(1+t,n)/(POW(1+t,n)-1))`, seguro `ROUND(monto*0.35/1000)`, compromiso `ROUND((descuentos+cuota_total)/salario,4)` (S-20). Control: SOL-26-003989 debe quedar con 717042 / 7000 / 724042 / 26065512 / 0.3986.

**Ensamble del agregado (sin relaciones JPA):** `SolicitudPersistenceAdapter.buscarPorIdYAgencia` hace `solicitudRepo.findByIdAndAgencia(id, agencia)` → `flatMap(e -> asociadoRepo.findById(e.asociadoId()).map(a -> mapper.aDominio(e, a)))`. Las solicitudes nunca se modifican, así que `SolicitudEntity implements Persistable<String>` con `isNew() = true` (INSERT con id asignado por la app). `AsociadoEntity implements Persistable<String>` con un campo `@Transient boolean nuevo` que fija el adaptador (`registrar` → true, `actualizar` → false).

**Concurrencia:**
- Ids: consecutivos con `AUTO_INCREMENT` de MySQL (`DatabaseClient`: `INSERT INTO consecutivo_x (creado_en) VALUES (NOW(6))` con `returnGeneratedValues("numero")`). Es atómico entre las 4 instancias, sin locks de aplicación. Los huecos por rollback se aceptan (ADR-010).
- Alta del asociado: `UNIQUE (tipo_documento, documento)`; la carrera entre dos altas termina en `DuplicateKeyException` → 409.
- Actualización del asociado: *last write wins* sin `@Version`. Cada solicitud guarda su propia foto de la oferta, así que dos actualizaciones casi simultáneas no corrompen ninguna oferta (riesgo R11).
- La transacción (`@Transactional` en `RadicarSolicitudUseCase`) cubre asociado, consecutivo y solicitud; si algo falla, no se guarda nada.

### 1.4 Configuración (Anexo A + pagadoras del Anexo B)
`application.properties` se convierte a **`application.yml`** y el bloque `libranza:` del Anexo A se copia casi literal (el *relaxed binding* de Spring acepta `plazo_meses`), más `libranza.pagadoras` (lista del Anexo B) y `seguridad.jwt.secreto: ${JWT_SECRET}`. `LibranzaProperties` (`@ConfigurationProperties`, en `infrastructure/config`) se transforma en el record de dominio `ParametrosLibranza` y en un `Map<String, Pagadora>`.

### 1.5 Contrato API (Anexo C, sin desviaciones)
JSON en **snake_case** con `@JsonNaming(SnakeCaseStrategy)` en cada record DTO. Va por DTO y no global para que también funcione en `WebTestClient.bindToController` (ADR-016; en Jackson 3 el paquete es `tools.jackson.databind…`, el desarrollador lo verifica).

**POST /solicitudes**: rol ANALISTA.
- `dto/in/RadicarSolicitudRequest(@Valid @NotNull AsociadoRequest asociado, @NotNull @Positive Long monto, @NotNull @Positive Integer plazoMeses)`.
- `dto/in/AsociadoRequest`: `tipoDocumento @NotBlank @Pattern("CC|CE|PA")` · `documento @NotBlank @Pattern("[A-Za-z0-9]{4,20}")` · `nombres @NotBlank @Size(max=120)` · `celular @NotBlank @Pattern("\\d{10}")` · `correo @NotBlank @Email @Size(max=120)` · `pagadoraId @NotBlank @Pattern("PAG-\\d{2}")` · `fechaIngreso @NotNull @PastOrPresent LocalDate` · `tipoContrato @NotBlank @Pattern("INDEFINIDO|FIJO")` · `salarioNeto @NotNull @Positive Long` · `descuentosVigentes @NotNull @PositiveOrZero Long`. Ambos records con `@JsonIgnoreProperties(ignoreUnknown = true)`. Los enums llegan como `String` con `@Pattern` para que el 400 diga el campo. Los rangos de monto y plazo los valida el dominio desde la configuración (RN-02, ADR-016).
- `dto/out/SolicitudRadicadaResponse(id, asociadoId, segmentoAplicado, tasaMensual BigDecimal, cuotaCapitalInteres long, Map<String,Long> seguros, cuotaTotal, totalAPagar, compromiso BigDecimal, List<String> advertencias, LocalDate vence)`.
- Respuestas: **201** + `Location: /solicitudes/{id}` · **400** `errores[{campo, motivo}]` · **401** · **403** · **422** `{codigo, detalle}` · 409 (carrera, fuera del contrato pero coherente con los criterios).

**GET /solicitudes/{id}**: rol ANALISTA.
- `dto/out/SolicitudResponse(id, estado, agencia, analista, radicada OffsetDateTime(-05:00), vence, monto, plazoMeses, segmentoAplicado, tasaMensual, cuotaCapitalInteres, seguros, cuotaTotal, totalAPagar, compromiso, advertencias, AsociadoResponse asociado)`.
- `dto/out/AsociadoResponse(id, tipoDocumento, documento "XXXXXX6789", nombres, celular "XXXXXX2210" o null, correo, pagadoraId, fechaIngreso, tipoContrato, salarioNeto, descuentosVigentes)`.
- Respuestas: **200** · **401** · **403** · **404** (no existe, otra agencia o id mal formado; mismo cuerpo).

**Identidad:** JWT HS256 (`Authorization: Bearer`), secreto `JWT_SECRET` de al menos 32 bytes, validado en local con `NimbusReactiveJwtDecoder.withSecretKey`. Validadores: firma, `exp`, claim `agencia` presente (si falta, 401). La claim `rol` se convierte en `ROLE_ANALISTA` y `pathMatchers("/solicitudes/**").hasRole("ANALISTA")`. Libres de autenticación: `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui*/**`. API stateless (`NoOpServerSecurityContextRepository`), CSRF deshabilitado porque no hay cookies de sesión.

### 1.6 Lecciones del incidente aplicadas al diseño (resumen para el POSTMORTEM)
| Hallazgo del 1 de diciembre | Lo que hace este corte |
|---|---|
| Caché con llave solo `id`, delante de la autorización: un HIT servía a cualquier agencia (09:14:20) | Sin caché (ADR-008). La agencia va **dentro de la consulta** (`WHERE id AND agencia`) y el dominio la vuelve a verificar (`esVisiblePara`) (ADR-007) |
| Caché sin tamaño máximo y TTL de 24 h: heap al 93 %, GC p99 de 1,9 s, POST p95 de 690 ms | No hay estado en memoria por solicitud; el heap no crece con el tráfico |
| Estado `VIGENTE` congelado en la caché (10:31) | El estado se calcula en cada lectura con un `Clock` de Bogotá (S-07) |
| Log con el documento completo (08:47:31 `doc=1020456789`) | Los logs solo llevan id, agencia y analista (sección 7 de los criterios) |
| La réplica y el front eran hipótesis falsas | El postmortem las descarta con la evidencia por hora (T-07) |

---

## 2. Paquetes (estructura obligatoria, un solo módulo de negocio)
```
com.ias.prueba
├── domain/
│   ├── model/      Segmento, Pagadora, TipoDocumento, TipoContrato, DocumentoIdentidad, Contacto, DatosLaborales,
│   │               AsociadoId, Asociado, SolicitudId, Analista, ParametrosLibranza, CuotaFrancesa, TipoSeguro, Seguro,
│   │               ReglaSeguro, SeguroVidaDeudor, SolicitudCredito, Compromiso, Advertencia, CodigoRechazo, Oferta,
│   │               SimuladorLibranza, Solicitud, EstadoSolicitud
│   ├── exception/  NegocioException, DatoInvalidoException, ReglaNegocioException, NoEncontradoException
│   └── port/       PagadoraCatalogoPort, AsociadoRepositoryPort, SolicitudRepositoryPort, ConsecutivoPort
├── application/
│   └── usecase/    RadicarSolicitudUseCase, RadicarSolicitudComando, ConsultarSolicitudUseCase
└── infrastructure/
    ├── entrypoint/rest/  SolicitudController, GlobalExceptionHandler
    │   ├── dto/in/       RadicarSolicitudRequest, AsociadoRequest
    │   ├── dto/out/      SolicitudRadicadaResponse, SolicitudResponse, AsociadoResponse
    │   └── mapper/       SolicitudRestMapper (Request → comando, dominio → Response)
    ├── persistence/      AsociadoEntity, SolicitudEntity, AsociadoR2dbcRepository, SolicitudR2dbcRepository,
    │   │                 AsociadoPersistenceAdapter, SolicitudPersistenceAdapter, ConsecutivoAdapter
    │   └── mapper/       AsociadoPersistenceMapper, SolicitudPersistenceMapper
    ├── security/         SeguridadConfig (SecurityWebFilterChain), JwtConfig (decoder + converter), AnalistaAutenticado
    └── config/           LibranzaProperties, LibranzaConfig (beans: ParametrosLibranza, Clock, List<ReglaSeguro>, SimuladorLibranza),
                          PagadoraConfiguracionAdapter
src/test/java/com/ias/prueba/herramientas/GenerarToken.java   (tarea Gradle generarToken, no va en producción)
```
Puertos:
- `PagadoraCatalogoPort.buscar(String id): Mono<Pagadora>`.
- `AsociadoRepositoryPort.buscarPorDocumento(DocumentoIdentidad): Mono<Asociado>`, `.registrar(Asociado): Mono<Asociado>`, `.actualizar(Asociado): Mono<Asociado>`.
- `SolicitudRepositoryPort.guardar(Solicitud): Mono<Solicitud>`, `.buscarPorIdYAgencia(String id, String agencia): Mono<Solicitud>`.
- `ConsecutivoPort.siguienteSolicitud(): Mono<Long>`, `.siguienteAsociado(): Mono<Long>`.

`AnalistaAutenticado` (infraestructura) lee `ReactiveSecurityContextHolder` y entrega un `Mono<Analista>` con `sub` y `agencia`. El controller depende de él, así las pruebas con `bindToController` lo simulan sin montar la cadena de seguridad.

---

## 3. Tareas

Convención para todas las tareas: el desarrollador implementa y hace el commit; el tester escribe las pruebas de los criterios de aceptación (patrón `dado_cuando_entonces`, `StepVerifier`, `bindToController`). Los tiempos ya incluyen la ronda de pruebas.

### [x] T-01 · Esqueleto del proyecto, configuración y manejo de errores (08:58 a 09:08, 10 min)
- **Cubre:** RF-03 (configuración), RF-05 (dependencias), RF-06, RNF-08.
- **Acciones:**
  - `git init` en la raíz del kit si no existe; `.gitignore` (`.env`, `build/`, `.gradle/`, `bin/`, `.idea/`).
  - `BITACORA.md` con la **hora de inicio 08:45** (confirmar).
  - `build.gradle`: agregar `spring-boot-starter-oauth2-resource-server` y `org.springdoc:springdoc-openapi-starter-webflux-ui` (versión compatible con Boot 4); **conservar** `spring-boot-starter-security` (el reto pide autenticación); quitar los starters de test que no se usen.
  - Borrar `PruebaApplicationTests` (`@SpringBootTest` va contra ADR-001 y necesitaría la BD y `JWT_SECRET`).
  - Pasar `application.properties` a `application.yml` con R2DBC, Flyway, `server.error.*`, actuator solo `health`, el bloque `libranza` del Anexo A y las pagadoras del Anexo B, y `seguridad.jwt.secreto: ${JWT_SECRET}`. Crear `.env.example`.
  - Crear `domain/exception/*`, `GlobalExceptionHandler` (≤ 8 métodos, con un util privado `aSnakeCase(campo)`), `LibranzaProperties` y `LibranzaConfig` (con `Clock.system(ZoneId.of("America/Bogota"))`).
- **Archivos:** `build.gradle`, `application.yml`, `.env.example`, `.gitignore`, `domain/exception/{NegocioException, DatoInvalidoException, ReglaNegocioException, NoEncontradoException}`, `infrastructure/entrypoint/rest/GlobalExceptionHandler`, `infrastructure/config/{LibranzaProperties, LibranzaConfig}`.
- **Criterios de aceptación:**
  - Dado un `DatoInvalidoException("monto", "debe estar entre 1000000 y 80000000")`, cuando el handler lo procesa, entonces responde 400 con `errores[0].campo = "monto"`.
  - Dado un `ReglaNegocioException(CAPACIDAD_INSUFICIENTE, "…")`, cuando el handler lo procesa, entonces responde 422 con `codigo = "CAPACIDAD_INSUFICIENTE"` y `detalle`.
  - Dado un `NoEncontradoException`, entonces 404 con `detail = "Solicitud no encontrada"`.
  - Dada una `RuntimeException("SQL…")`, entonces 500 con `detail = "Error interno"` y sin el mensaje técnico.
  - Dado un error de Bean Validation sobre `asociado.salarioNeto`, entonces `campo = "asociado.salario_neto"`.
- **Commit:** `chore: esqueleto, configuración del Anexo A y manejo de errores`.

### [x] T-02 · Dominio: simulación de la oferta (09:08 a 09:20, 12 min)
- **Cubre:** RN-01 a RN-09, RN-16 (cálculo puro, sin E/S).
- **Archivos (`domain/model`):** `Segmento`, `Pagadora`, `TipoContrato`, `DatosLaborales`, `ParametrosLibranza`, `CuotaFrancesa`, `TipoSeguro`, `Seguro`, `ReglaSeguro`, `SeguroVidaDeudor`, `SolicitudCredito`, `Compromiso`, `Advertencia`, `CodigoRechazo`, `Oferta`, `SimuladorLibranza`.
- **Patrón:** Strategy `ReglaSeguro` (lista inyectada), para que `SimuladorLibranza` cumpla complejidad ≤ 6 y no cambie al agregar el seguro de desempleo.
- **Criterios de aceptación (pruebas de dominio con `ParametrosLibranza` del Anexo A):**
  - Dado ASO-0001 (PAG-02 B, ingreso 2024-06-01, salario 4.200.000, descuentos 950.000), cuando se simulan 20.000.000 a 36 meses el 2026-12-11, entonces segmento B, tasa 0.0145, cuota 717042, `VIDA_DEUDOR` 7000, cuota total 724042, total 26065512, compromiso 0.3986 y sin advertencias.
  - Dado un asociado con 8 meses en PAG-01 (A), cuando se simula cualquier monto, entonces el segmento es B y la tasa 0.0145. (Parametrizada con 11 meses y 29 días → B; 12 meses exactos → A.)
  - Dado un asociado con 3 meses en PAG-03 (C), cuando se simula, entonces `ReglaNegocioException` con `SEGMENTO_NO_FINANCIABLE`.
  - Dada PAG-05 (sin convenio), entonces `PAGADORA_SIN_CONVENIO`, aunque el compromiso también falle (orden RN-16).
  - Dado ASO-0003 (C, salario 5.600.000, descuentos 2.300.000), cuando se simulan 20.000.000 a 36 meses, entonces `CAPACIDAD_INSUFICIENTE`.
  - Dado ASO-0004 (A, 8.000.000 a 12 meses), entonces cuota 715289, seguro 2800, compromiso 0.4219 y `COMPROMISO_ALTO`.
  - Bordes parametrizados del compromiso: exactamente el 50 % → radica con `COMPROMISO_ALTO`; 50 % + 1 peso → `CAPACIDAD_INSUFICIENTE`; exactamente el 40 % → sin advertencia.
  - Monto 999.999 o 80.000.001, o plazo 11 o 73 → `DatoInvalidoException` con el campo correcto; 1.000.000 / 80.000.000 / 12 / 72 → válidos.
- **Commit:** `feat(dominio): simulación de cuota, seguros y compromiso de la libranza`.

### [x] T-03 · Persistencia: tablas, semilla, adaptadores y consecutivos (09:20 a 09:30, 10 min)
- **Cubre:** RF-03 (semilla), RN-12 (persistir la actualización), RN-14 (ids), la parte de datos de RN-11.
- **Archivos:**
  - `domain/model/{TipoDocumento, DocumentoIdentidad, Contacto, AsociadoId, Asociado, SolicitudId, Analista, EstadoSolicitud, Solicitud}`, `domain/port/{AsociadoRepositoryPort, SolicitudRepositoryPort, ConsecutivoPort, PagadoraCatalogoPort}`.
  - `db/migration/V1__crear_tablas.sql`, `V2__semilla.sql`.
  - `persistence/{AsociadoEntity, SolicitudEntity, AsociadoR2dbcRepository (findByTipoDocumentoAndDocumento), SolicitudR2dbcRepository (findByIdAndAgencia), AsociadoPersistenceAdapter, SolicitudPersistenceAdapter, ConsecutivoAdapter}`, `persistence/mapper/{AsociadoPersistenceMapper, SolicitudPersistenceMapper}` (conversión CSV ↔ `List<Advertencia>`, columna `seguro_vida_deudor` ↔ `List<Seguro>`, `Instant` ↔ `LocalDateTime` UTC).
  - `config/PagadoraConfiguracionAdapter`.
- **Criterios de aceptación:**
  - Dado un repositorio simulado que devuelve la entidad de SOL-26-003989 y la del ASO-0001, cuando se llama `buscarPorIdYAgencia("SOL-26-003989", "AG-12")`, entonces llega una `Solicitud` con el asociado armado y cuota total 724042.
  - Dado `findByIdAndAgencia` vacío, entonces `Mono` vacío (verifica que se consultó con la agencia, usando `verify` con argumentos).
  - Dado un `Asociado` nuevo, cuando se llama `registrar`, entonces se guarda una entidad con `isNew() = true`; con `actualizar`, `isNew() = false`.
  - Dada una `Solicitud`, cuando se mapea a entidad y de vuelta, entonces se conservan advertencias, seguros, `radicada` (UTC) y `vence`.
  - `AsociadoId.de(6)` = "ASO-0006"; `SolicitudId.de(2026-12-11, 3990)` = "SOL-26-003990"; `SolicitudId.de(…, 1234567)` = "SOL-26-1234567".
  - `DocumentoIdentidad(CC, "1020456789").enmascarado()` = "XXXXXX6789"; con "998812", "XX8812"; `Contacto(null, null).celularEnmascarado()` vacío.
  - `Solicitud.radicar` con ahora = 2026-12-12T04:30Z (23:30 del 11 en Bogotá) → vence 2026-12-21; `estadoAl(2026-12-21)` = VIGENTE; `estadoAl(2026-12-22)` = VENCIDA.
  - `Asociado.actualizarCon(nuevosDatos, nuevoContacto)` conserva el id, el documento y los nombres, y cambia el salario y el celular.
  - Verificación manual: `bootRun` aplica V1 y V2; `SELECT cuota_total FROM solicitud WHERE id='SOL-26-003989'` = 724042.
- **Commit:** `feat(persistencia): tablas, semilla y adaptadores R2DBC`.

### [x] T-04 · Caso de uso Radicar + POST /solicitudes de punta a punta (09:30 a 09:42, 12 min)
- **Cubre:** RF-01, RF-04, RN-01 a RN-12, RN-14, RN-16.
- **Archivos:**
  - `application/usecase/{RadicarSolicitudComando (asociado + monto + plazo), RadicarSolicitudUseCase}`.
  - `rest/SolicitudController` (método POST), `dto/in/{RadicarSolicitudRequest, AsociadoRequest}`, `dto/out/SolicitudRadicadaResponse`, `mapper/SolicitudRestMapper`.
  - `security/AnalistaAutenticado` (en esta tarea puede ser solo la interfaz con un bean; la lectura real del token se completa en T-05).
- **Flujo de `ejecutar(comando, analista)` (`@Transactional`, pasos privados ≤ 30 líneas):**
  1. `pagadoras.buscar(id).switchIfEmpty(error PAGADORA_SIN_CONVENIO)`.
  2. `map(p -> simulador.simular(solicitudCredito(fecha Bogotá del Clock), p))` (si lanza, no se escribe nada).
  3. `asociados.buscarPorDocumento(doc).map(a -> a.actualizarCon(…)).flatMap(asociados::actualizar).switchIfEmpty(Mono.defer(registrarNuevo))`, donde `registrarNuevo` pide `consecutivos.siguienteAsociado()`.
  4. `consecutivos.siguienteSolicitud()` → `SolicitudId.de(fecha, n)`.
  5. `Solicitud.radicar(...)` → `solicitudes.guardar`.
  6. Log INFO `solicitud radicada id={} agencia={} analista={}` (sin documento ni nombres). Los 422 se registran en WARN con el `codigo`.
- **Criterios de aceptación:**
  - **(Gherkin 1)** Dado el asociado del ejemplo del Anexo C con 30 meses en PAG-02, cuando el analista radica 20.000.000 a 36 meses (Clock 2026-12-11), entonces el caso de uso devuelve cuota total 724042 sin advertencias, y el controller responde 201 con `cuota_total: 724042`, `seguros.VIDA_DEUDOR: 7000`, `vence: "2026-12-21"`, `Location: /solicitudes/SOL-26-…` y los nombres JSON en snake_case.
  - **(Gherkin 2)** Dado un asociado con 8 meses en una pagadora de segmento A, cuando radica, entonces `segmento_aplicado: B` y `tasa_mensual: 0.0145`.
  - **(Gherkin 3)** Dado un compromiso mayor al 50 %, cuando radica, entonces 422 con `codigo: CAPACIDAD_INSUFICIENTE` y **no se guarda nada** (`verify(asociados, never()).registrar/actualizar`, `verify(consecutivos, never())`, `verify(solicitudes, never()).guardar`).
  - Dado un documento existente, cuando radica, entonces se llama `actualizar` (no `registrar`) y la respuesta trae su `asociado_id`.
  - Dado un documento nuevo, entonces se llama `siguienteAsociado` y `registrar`, y `asociado_id = ASO-0006`.
  - Dada PAG-05 o una pagadora inexistente → 422 `PAGADORA_SIN_CONVENIO`. Dado ASO-0005 → 422 `SEGMENTO_NO_FINANCIABLE`.
  - Dado un body sin `asociado.documento`, con `celular: "123"` o con `tipo_documento: "TI"`, entonces 400 con el campo en snake_case (`asociado.documento`, …). Dado un JSON malformado → 400.
  - Dado `monto: 900000` → 400 con `campo: "monto"`.
- **Commit:** `feat(radicacion): POST /solicitudes con cálculo, capacidad y alta o actualización del asociado`.

### [x] T-05 · Seguridad: JWT local, roles y herramienta de token (09:42 a 09:50, 8 min)
- **Cubre:** RF-05, RN-15, RNF-05.
- **Archivos:** `security/{SeguridadConfig, JwtConfig, AnalistaAutenticado}`; `src/test/java/.../herramientas/GenerarToken` + tarea `generarToken` (`JavaExec`) en `build.gradle` (`.\gradlew.bat generarToken --args="l.rendon AG-12 ANALISTA"`).
- **Criterios de aceptación:**
  - Dado un JWT firmado con el secreto, `rol=ANALISTA` y `agencia=AG-12`, cuando el converter lo procesa, entonces la autoridad es `ROLE_ANALISTA`.
  - Dado un JWT sin claim `agencia`, cuando el decoder lo valida, entonces falla (401).
  - Dado un JWT firmado con otro secreto o expirado, entonces falla (401).
  - Dado un contexto de seguridad con un JWT de `sub=p.vargas` y `agencia=AG-07`, cuando se llama `AnalistaAutenticado.obtener()`, entonces `Analista("p.vargas", "AG-07")` (con `StepVerifier` y `ReactiveSecurityContextHolder.withAuthentication`).
  - Manual (curl, y luego en la evidencia del README): sin token → 401; token con `rol=AUDITOR` → 403; token ANALISTA → 201.
  - *Si sobra tiempo:* prueba de la cadena con `WebTestClient.bindToController(...).webFilter(new WebFilterChainProxy(cadena))` para 401 y 403.
- **Commit:** `feat(seguridad): JWT HS256 local con claims sub, agencia y rol`.

### [x] T-06 · Caso de uso Consultar + GET /solicitudes/{id} (09:50 a 10:00, 10 min). **Cierre de CRED-201**
- **Cubre:** RF-02, RN-10, RN-11, RN-13, RNF-02, RNF-04.
- **Archivos:** `application/usecase/ConsultarSolicitudUseCase` (`@Transactional(readOnly = true)`); el GET en `SolicitudController`; `dto/out/{SolicitudResponse, AsociadoResponse}`; métodos de respuesta en `SolicitudRestMapper` (si pasa de 10 métodos, separar en `ConsultaSolicitudRestMapper`).
- **Flujo:** `solicitudes.buscarPorIdYAgencia(id, analista.agencia()).filter(s -> s.esVisiblePara(analista)).switchIfEmpty(Mono.error(new NoEncontradoException(...)))` y luego `map` a una vista con `estadoAl(LocalDate.now(clock))`.
- **Criterios de aceptación:**
  - **(Gherkin 4)** Dada una solicitud radicada en AG-12, cuando un analista de AG-07 la consulta, entonces 404 con el mismo cuerpo que un id inexistente (el puerto se llama con `"AG-07"`, y el dominio la descarta si el adaptador devolviera una de otra agencia).
  - Dado SOL-26-003989 consultado por AG-12 el 2026-12-14, entonces 200 con `estado: VENCIDA` (vence 2026-12-11), `asociado.documento: "XXXXXX6789"` y la oferta guardada.
  - Dada una solicitud que vence el 2026-12-21, consultada el 21 → `VIGENTE`; el 22 → `VENCIDA`.
  - Dado un asociado con celular "3157782210" → `"XXXXXX2210"`; sin celular → `null`.
  - Dado el id "abc" → 404.
  - El controller responde `application/json` con nombres en snake_case.
- **Al terminar:** `.\gradlew.bat build` en verde, verificación manual por curl de los 4 escenarios Gherkin y **hora de cierre de CRED-201 en `BITACORA.md`**.
- **Commit:** `feat(consulta): GET /solicitudes/{id} aislado por agencia y enmascarado`.

### [x] T-07 · CRED-203: POSTMORTEM, MATRIZ-RIESGOS y COMO-EXTENDER (10:00 a 10:15, 15 min)
- **Cubre:** RF-07, RF-08, RF-09.
- **`POSTMORTEM.md` (contenido ya analizado, para redactar):**
  - **Qué pasó / para quién / cuánto:** 07:12, despliegue de api-creditos 3.2.0 con caché en memoria (llave = solo `id`, sin tamaño máximo, TTL 24 h). Exposición de **07:12 a 11:02 (3 h 50 min)**; primer reporte a las 09:16; mitigado a las 11:02 apagando la bandera (1 h 46 min desde el primer reporte); sin reportes nuevos desde las 11:03. **19 solicitudes** vistas por analistas de otra agencia (AG-07 y al menos dos agencias más), con asociados afectados → notificación por Ley 1581. Efectos secundarios: degradación del POST (p95 690 ms, 5xx 4 %, GC p99 1.900 ms a las 10:50) y estados vencidos mostrados como `VIGENTE`.
  - **Causa raíz y capa:** capa de **aplicación/servicio de api-creditos (back-end)**. La caché de respuestas del GET estaba **antes** del control de autorización por agencia y su llave no incluía la agencia: el control se hacía solo en el camino MISS (consulta a la BD). No es la BD, ni el front, ni la infraestructura.
  - **Evidencia por hora:** 07:12 nota del cambio (llave `id`, sin tamaño, 24 h) · 09:13:55 AG-12 / l.rendon, MISS, 200 (la dueña llena la caché) · **09:14:20 AG-07 / p.vargas, HIT, 200 en 3 ms** (la misma solicitud servida a otra agencia) · 09:16 reporte de p.vargas · 09:41:07 AG-07, MISS, **404** sobre SOL-26-003921 y 10:02:12 AG-21 (dueña), MISS, 200: sin caché la autorización funciona · heap 48 % → 55 % → 81 % → 93 % y GC p99 30 → 1.900 ms entre 07:00 y 10:50, consistente con una caché sin límite · 11:02 se apaga `consulta-cache` · 11:03 cesan los reportes · 11:15 heap 52 %, GC 35 ms, POST 150 ms, GET 205 ms (vuelve a la línea base sin caché) · 10:31 una vencida se ve `VIGENTE`: respuesta congelada hasta 24 h.
  - **Hipótesis descartadas:** (1) *front 5.1.0* (09:58): los reportes cesaron a las 11:03 con el apagado de la bandera, **antes** del rollback del front a las 11:25, que no cambió las métricas; además el log muestra que el API respondió 200 con HIT. (2) *Réplica atrasada* (10:20): explica el 22 % de 5xx de 40 s a las 08:05, pero la réplica se puso al día a las 08:09 (confirmado a las 12:30) y la fuga siguió hasta las 11:02; los datos viejos no explican datos de **otra agencia**. (3) *Subir a 8 instancias* (10:52): cada instancia tendría su propia caché sin límite; habría más memoria total, pero no corrige ni la fuga ni el crecimiento.
  - **Acciones:** la agencia va en la consulta y en el dominio; prueba automatizada de aislamiento entre agencias (incluido el caso con caché); nada de datos personales en los logs (el log de las 08:47:31 trae el documento completo); toda caché con tamaño máximo, TTL corto y métrica; el estado se calcula al leer; revisión de seguridad obligatoria para cambios con bandera que tocan datos personales; alerta de heap > 80 %.
  - **Petición de las 15:40 sin reabrir la fuga:** (1) medir primero: el GET de este corte es una lectura por PK + agencia y un PK de asociado, y debería cumplir < 150 ms sin caché (meta verificable con k6); (2) si aun así hace falta una caché: llave `(agencia, id)` o caché **después** de la autorización; **sin datos personales** en la caché (RNF-03: solo la foto financiera de la oferta, y el asociado se lee por PK), tamaño máximo acotado, TTL corto, estado calculado al leer, invalidación innecesaria porque la solicitud es inmutable; (3) encenderla con bandera por agencia piloto, con una prueba automática de acceso cruzado (AG-07 pide una de AG-12 después de un HIT → 404) como compuerta del despliegue.
- **`MATRIZ-RIESGOS.md`:** matriz 3×3 de probabilidad × impacto a partir de `docs/RIESGOS.md` (R2 y R5 a R14), cada uno con su mitigación y su responsable (rol: desarrollador, líder técnico, SRE, DBA, oficial de seguridad/datos).
- **`COMO-EXTENDER.md` (seguro de desempleo, Anexo E), paso a paso para un junior:**
  1. `TipoSeguro.DESEMPLEO`.
  2. `libranza.seguro_desempleo_por_mil_mensual: 1.20` en `application.yml` + `LibranzaProperties` + `ParametrosLibranza`.
  3. `SolicitudCredito` lleva `seguroDesempleo` (boolean).
  4. Nueva clase `SeguroDesempleo implements ReglaSeguro`: vacío si no se eligió; con contrato FIJO lanza `ReglaNegocioException` (un nuevo `CodigoRechazo`, p. ej. `SEGURO_DESEMPLEO_NO_APLICA`, que el junior registra en un ADR); si no, `monto × 1,20 / 1000` `HALF_UP`.
  5. Registrarla en la lista de `LibranzaConfig`.
  6. `AsociadoRequest`/`RadicarSolicitudRequest` con `seguro_desempleo` (`Boolean`, por defecto false) y el mapper.
  7. `V3__seguro_desempleo.sql`: `ALTER TABLE solicitud ADD seguro_desempleo BIGINT NULL` + el mapper de persistencia.
  8. La respuesta muestra `seguros.DESEMPLEO`.
  9. Pruebas: 20.000.000 con desempleo → 24.000 adicionales y el compromiso lo incluye; FIJO → 422; sin elegirlo → igual que hoy.
  10. Correr `.\gradlew.bat test`.
- **Commit:** `docs: postmortem, matriz de riesgos y guía de extensión (CRED-203)`.

### [x] T-08 · Medición de rendimiento del POST a 8 rps (10:15 a 10:22, 7 min)
- **Cubre:** RNF-01 y RNF-06 (y RNF-02 si sobra tiempo).
- **Herramienta (decisión de Santiago):** no hay k6 ni Docker con acceso a `grafana/k6`, ni otra herramienta de carga instalada (verificado: k6, hey, ab, jmeter, oha y wrk no están). Se usa un **script Node.js sin dependencias** (Node ya está instalado; `fetch` nativo).
- **Archivos:** `carga/radicar-8rps.mjs`: tasa de llegada constante (un `setInterval` de 125 ms lanza un POST sin esperar al anterior, 8/s durante 60 s = 480 solicitudes), documento distinto por iteración, monto dentro de la capacidad, token en `process.env.TOKEN`, URL en `process.env.URL` (por defecto `http://localhost:8080`). Al final ordena las latencias y muestra p50, p95, p99, máximo, tasa real y % de 201; sale con código 1 si p95 ≥ 300 ms. Se ejecuta con `node carga/radicar-8rps.mjs`.
- **Evidencia:** salida en `docs/evidencia/rendimiento-post.txt` (p95, tasa real, % de 201).
- **Criterio de aceptación:** dado `bootRun` con la semilla, cuando el script sostiene 8 POST/s durante 60 s, entonces p95 < 300 ms y 100 % de respuestas 201. Si falla, se registra tal cual en ADR-014 (no se oculta).
- **Limitación aceptada:** el generador corre en la misma máquina que la API y MySQL; mide latencia cliente a servidor en local, no la red de agencia.
- *Si sobra tiempo:* el mismo script con `MODO=get` para el GET (p95 < 150 ms).
- **Commit:** `test(rendimiento): medición del POST a 8 rps con script Node`.

### [x] T-09 · Documentación y entrega (10:22 a 10:42, 20 min)
- **Cubre:** RF-06, RF-11, RF-12.
- **Acciones:**
  - `README.md` en la raíz: prerrequisitos, `docker compose up -d`, `JWT_SECRET`, `bootRun`, **un comando de pruebas** (`cd prueba; .\gradlew.bat test`), generar el token, ejemplos curl de POST y GET, Swagger, arquitectura en 10 líneas, supuestos (enlace a ADR-012).
  - `docs/adr/`: transcribir ADR-001 a ADR-016 desde `docs/DECISIONES.md` (un archivo por ADR, plantilla del Anexo F), completar la **Evidencia** con los archivos, pruebas y commits reales, y escribir ADR-014 (verificación) con los resultados.
  - Dejar `DECISIONES.md` como índice.
  - `BITACORA.md`: hora de fin, lo que faltó y cómo lo haría.
  - `/revisar todo` (corregir solo lo bloqueante).
  - `CHECKLIST-ENTREGA`.
- **Commit:** `docs: README, ADR y bitácora`.

### T-10 · CRED-202 pantalla «Radicar libranza» — **RECORTADA (decisión de Santiago, 2026-12-14)**
- **Cubre:** RF-10, RNF-07. **No se implementa:** solo back-end. ADR-013 la declara no hecha y describe, con esta propuesta, cómo se haría. El tiempo liberado va a pruebas, rendimiento y documentación.
- **Propuesta que se documenta en ADR-013 (no se construye):** una sola página estática en `src/main/resources/static/` (HTML + JS sin framework, mismo origen, sin CORS):
  - `<label>` en cada campo; plazo con `<input type="number" min=12 max=72>`, operable con teclado.
  - Montos normalizados quitando `$`, espacios y puntos.
  - Errores del 400 asociados al campo con `aria-describedby` y una región `aria-live`.
  - Token y datos **solo en memoria** (nada en `localStorage`/`sessionStorage`).
  - «Nueva atención» y 5 minutos de inactividad hacen `form.reset()`, limpian el resultado y borran las variables.
  - Documento y celular enmascarados en el resultado.
  - Pruebas: unitarias de la normalización de montos y revisión automática con `npx @axe-core/cli http://localhost:8080`.
- Requiere `permitAll` para `/` e `/index.html` en la cadena de seguridad.

---

## 4. Orden y presupuesto
| # | Bloque | Inicio | Fin | Min | Hito |
|---|---|---|---|---|---|
| 0 | Lectura y plan (este documento) + confirmación de Santiago | 08:45 | 08:58 | 13 | Plan confirmado |
| T-01 | Esqueleto, configuración y errores | 08:58 | 09:08 | 10 | BITACORA: hora de inicio |
| T-02 | Dominio: simulación | 09:08 | 09:20 | 12 | Ejemplo 724.042 en verde |
| T-03 | Persistencia y semilla | 09:20 | 09:30 | 10 | Flyway aplica |
| T-04 | Radicar POST de punta a punta | 09:30 | 09:42 | 12 | Gherkin 1 a 3 |
| T-05 | Seguridad JWT | 09:42 | 09:50 | 8 | 401 / 403 |
| T-06 | Consultar GET | 09:50 | 10:00 | 10 | **CRED-201 cerrado (BITACORA)** |
| T-07 | CRED-203 | 10:00 | 10:15 | 15 | Tres documentos |
| T-08 | Script Node a 8 rps | 10:15 | 10:22 | 7 | Evidencia de rendimiento |
| T-09 | ADR, README, BITACORA, revisión, entrega | 10:22 | 10:42 | 20 | **BITACORA: hora de fin** |
| — | Holgura | 10:42 | 10:45 | 3 | — |
| T-10 | CRED-202 | — | — | 0 | **Recortada**: solo back-end (ADR-013) |

> Nota 09:10: la confirmación del plan terminó ~12 min después de lo previsto (08:58). El retraso se absorbe con la holgura y el tiempo que liberó recortar T-10.

**Recorte si el tiempo se va:** primero el GET de T-08, luego la prueba de la cadena de seguridad de T-05. **Nunca** se recorta T-06 (Gherkin 4, el aislamiento, es el corazón del incidente) ni T-07 (prioridad 2 del enunciado). Si a las 10:00 CRED-201 no está cerrado, T-07 se reduce a 10 min usando el contenido de esta sección y T-08 se intenta igual (es verificación mínima obligatoria).
