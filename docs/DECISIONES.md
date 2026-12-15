# Decisiones (de trabajo) — DS-BE-20261119-a8nv
Inicio: **19:37** (2026-12-14) · Fin de la Parte 1: **20:26** (3 endpoints con sus pruebas en verde, commit 9537d81) · Fin: _pendiente_

> En la entrega, el documentador pasa estas ADR a `DECISIONES.md` en la raíz con la **plantilla de la sección 8 del enunciado** (D-xx: Tema · Contexto · Alternativas · Decisión · Por qué · Consecuencias · Dónde se ve). Los supuestos S-01…S-16 están en `docs/ANALISIS.md` §7.

| ADR | Decisión en una línea | Tema |
|---|---|---|
| ADR-001 | Solo pruebas unitarias por capa, sin contexto Spring ni BD | pruebas |
| ADR-002 | Mappers manuales dedicados, sin MapStruct | diseño |
| ADR-003 | Java 21 + Spring Boot 4 + WebFlux + R2DBC + MySQL 8.4 + Flyway | stack |
| ADR-004 | Autenticación simulada con `X-Usuario`; sin login ni JWT (desviación de la preferencia) | seguridad |
| ADR-005 | El POST decide y guarda; el pago lo hace después un procesador programado (outbox en la tabla reembolso) | arquitectura |
| ADR-006 | `referencia_cliente = "RE"+id` determinística como garantía de pago único | datos/integración |
| ADR-007 | Idempotencia de la app en MySQL (`UNIQUE(asegurado, idempotency_key)`), no en Redis | datos |
| ADR-008 | CUFE normalizado a minúsculas + `UNIQUE(cufe)` + búsqueda por igualdad | rendimiento |
| ADR-009 | `SELECT … FOR UPDATE` sobre el asegurado para el deducible | datos/concurrencia |
| ADR-010 | Reglas de radicación como Strategy en cadena; plan como enum con datos | patrón |
| ADR-011 | Visibilidad: diagnóstico por rol, documento y cuenta siempre enmascarados, 404 al no dueño | seguridad |
| ADR-012 | Datos de 4.1 cargados por Flyway con los 8 reembolsos ya liquidados | datos |
| ADR-013 | Dinero en `BigDecimal` escala 0, HALF_UP por componente | diseño |
| ADR-014 | Puerto del banco con dos adaptadores (HTTP y simulado) y contrato con stub Reactor Netty | integración/pruebas |
| ADR-015 | Sin Redis, RabbitMQ, Resilience4j ni circuit breaker | lo que no se hace |
| ADR-016 | Id `BIGINT AUTO_INCREMENT` desde 7101 y código `RE-<id>` en la API | datos |
| ADR-017 | JSON snake_case con `@JsonProperty` explícito | diseño |
| ADR-018 | Paquetes por agregado en cada capa | arquitectura |
| ADR-019 | Medición de carga con un cliente Java (`JavaExec`) a 6/s | pruebas/rendimiento |
| ADR-020 | Pool R2DBC de 10 conexiones por pod | operación |

---
### ADR-001 Pruebas unitarias por capa, sin contexto Spring ni BD
- **Contexto:** 2 h; el enunciado pide pruebas unitarias con un solo comando.
- **Alternativas:**
  - `@SpringBootTest` + Testcontainers: realista, pero lento y frágil en 2 h.
  - Unitarias con Mockito + `StepVerifier` + `WebTestClient.bindToController`: rápidas y deterministas.
- **Decisión:** unitarias por capa. Además, la prueba de contrato del banco levanta un stub HTTP real en memoria.
- **Consecuencias:** las consultas SQL, el `FOR UPDATE` y las constraints no se prueban automáticamente (riesgo R7). Se verifican a mano con la app arriba y en la medición.

### ADR-002 Mappers manuales dedicados
- **Alternativas:** MapStruct (menos código, pero "magia" por generación) o manuales (explícitos y fáciles de explicar).
- **Decisión:** `ReembolsoRestMapper` y los `XxxPersistenceMapper`, sin lógica de negocio.

### ADR-003 Stack reactivo
- **Decisión:** Java 21, Spring Boot 4, Gradle Wrapper, WebFlux, Spring Data R2DBC (`r2dbc-mysql`), MySQL 8.4, Flyway por JDBC y springdoc.
- **Por qué:** con un pico de 6/s y un banco de p99 6 s, un modelo no bloqueante no amarra hilos esperando la red. Es el stack preparado para la prueba.
- **Consecuencias:** R2DBC no tiene relaciones, así que los agregados se arman en el adaptador.

### ADR-004 Autenticación simulada por `X-Usuario`, sin `POST /auth/login` (desviación consciente)
- **Contexto:** la preferencia de Santiago (CLAUDE.md) es un login JWT siempre que haya token. El enunciado define "autenticación simulada: cada petición trae el encabezado X-Usuario con rol y código" y excluye "integración con proveedores reales de autenticación; más endpoints".
- **Alternativas:**
  - (a) Login + JWT HS256: es más seguro, pero contradice el contrato, agrega un endpoint y obligaría a la app a cambiar.
  - (b) Spring Security con un filtro que lea `X-Usuario`: más piezas sin beneficio real, porque el encabezado igual se puede falsificar.
  - (c) Parsear `X-Usuario` en la frontera y autorizar en el dominio (`Usuario.exigir…`).
- **Decisión:** (c). Se quitan `spring-boot-starter-security`, `…-oauth2-authorization-server` y sus starters de test.
- **Por qué:** el enunciado manda y prohíbe endpoints extra. Las reglas de acceso quedan en el dominio, son probables y siguen sirviendo cuando se cambie la fuente de identidad.
- **Consecuencias:** cualquiera puede falsificar `X-Usuario` (R2). En producción la identidad vendría de un IdP o un gateway (JWT validado) y solo cambiaría `UsuarioHeaderMapper`.

### ADR-005 Pago diferido: el POST no llama al banco
- **Contexto:** el banco tiene p99 de 6 s, ~2 % de 503 o timeouts de 15 s, un máximo de **5 req/s** y mantenimiento los domingos. La app espera 5 s. El pico de diciembre es **6 radicaciones/s**. El incidente ocurrió por enviar la transferencia dentro de la transacción.
- **Alternativas:**
  - (a) Llamar al banco en el POST después del commit: p95 > 3 s, 429 en el pico y respuestas perdidas.
  - (b) RabbitMQ con consumidor: robusto, pero agrega infraestructura y no la piden.
  - (c) La tabla `reembolso` como outbox: el POST guarda `pago_en_proceso` y un `@Scheduled` reactivo envía y concilia a ≤ 4 req/s.
- **Decisión:** (c).
- **Por qué:** cumple "si el banco no está disponible, el reembolso se decide igual y queda en pago_en_proceso", respeta el límite de 5 req/s y nunca hay un efecto externo dentro de una transacción.
- **Consecuencias:** el pago no sale en la misma petición (el banco igual procesa al día hábil siguiente). Si hay varios pods, cada uno debe ajustar su ritmo (R5). El backlog del pico se vacía en horas (R4).

### ADR-006 Referencia determinística para el pago único
- **Contexto:** el banco recuerda la Idempotency-Key solo 24 h, pero rechaza una `referencia_cliente` repetida de cualquier fecha. La app reintenta hasta 7 días.
- **Alternativas:**
  - (a) Una Idempotency-Key aleatoria por intento: es la causa del incidente.
  - (b) Una Idempotency-Key estable: sola no alcanza, porque solo cubre 24 h.
  - (c) `referencia_cliente = "RE"+id`, también usada como Idempotency-Key. Un 422 `referencia_repetida` se trata como "ya existe" y se concilia con GET.
- **Decisión:** (c).
- **Por qué:** la unicidad la garantiza el banco para siempre. Un timeout o un 503 se reintentan sin riesgo, y los "31 creados pese al 503" se descubren por GET.
- **Consecuencias:** la referencia depende del id (`RE7103`, 6 caracteres de 20 posibles).

### ADR-007 Idempotencia de la app en MySQL, no en Redis
- **Alternativas:**
  - Redis `SET NX` con TTL: rápido, pero la app reenvía hasta 7 días, el registro queda fuera de la transacción del reembolso y es otra pieza que puede caerse.
  - Columna `idempotency_key` con `UNIQUE(asegurado, idempotency_key)` en la misma fila.
- **Decisión:** MySQL.
- **Por qué:** la respuesta guardada es el propio reembolso, queda atómica con su creación y no vence.
- **Consecuencias:** un índice más en una tabla de 4,2 M filas, con un costo de escritura menor.

### ADR-008 CUFE normalizado + UNIQUE
- **Contexto:** el incidente: `LOWER(cufe) = LOWER(:cufe)` hacía full scan de 4,18 M filas y el índice no se usaba.
- **Alternativas:**
  - Índice funcional `((LOWER(cufe)))` de MySQL 8: arregla la lectura, pero deja datos mixtos.
  - Collation case-insensitive: implícito y fácil de romper.
  - Normalizar a minúsculas en el dominio (`Cufe`) + `CHECK(cufe = LOWER(cufe))` + `UNIQUE`.
- **Decisión:** normalizar.
- **Por qué:** búsqueda por igualdad O(log n), y la BD impide el duplicado aun en carrera.
- **Consecuencias:** al migrar el histórico, el 18 % en mayúsculas exige un `UPDATE … LOWER` y depurar duplicados (R9).
- **Detalle de implementación (T-02):** la columna `cufe` usa `CHARACTER SET ascii COLLATE ascii_bin`. Con la collation del servidor (`utf8mb4_unicode_ci`, sin distinguir mayúsculas) el `CHECK (cufe = LOWER(cufe))` siempre era verdadero; se comprobó insertando un CUFE en mayúsculas, que pasó. Con `ascii_bin` el CHECK lo rechaza (ERROR 3819) y la búsqueda por igualdad sigue usando el índice UNIQUE.

### ADR-009 Concurrencia del deducible: `FOR UPDATE` sobre el asegurado
- **Contexto:** la app 5.2 envía en paralelo las facturas del mismo asegurado. El saldo de deducible se lee y luego se escribe.
- **Alternativas:**
  - `@Version` optimista: con contención esperada en el mismo asegurado daría 409 a la app.
  - `UPDATE` condicional: no basta, porque el valor a aplicar depende del saldo leído.
  - Redis lock: infraestructura extra.
  - `SELECT … FOR UPDATE` en la transacción del caso de uso.
- **Decisión:** `FOR UPDATE`, con `CHECK` en BD e invariante del dominio como respaldo.
- **Por qué:** serializa solo al mismo asegurado, la transacción es corta (sin llamadas externas) y es fácil de explicar.
- **Consecuencias:** las radicaciones del mismo asegurado esperan su turno (milisegundos).

### ADR-010 Reglas como Strategy en cadena; plan como enum
- **Alternativas:** `if/else` en el caso de uso (complejidad mayor a 6 y lógica fuera del dominio) o una lista ordenada de `ReglaRadicacion` en el dominio.
- **Decisión:** `EvaluadorRadicacion` con `ReglaPlazo`, `ReglaVigencia`, `ReglaTarifa` y `ReglaCoberturaPlan`. `Plan` es un enum con deducible, porcentaje y tipos cubiertos.
- **Por qué:** una regla por clase, probable en aislamiento; un plan o una regla nueva no tocan las existentes.

### ADR-011 Visibilidad de datos sensibles
- **Decisión:**
  - el diagnóstico solo para el auditor y el dueño;
  - el documento y la cuenta enmascarados para **todos** (S-08);
  - un asegurado que consulta un reembolso ajeno recibe 404 (S-09);
  - `toString` enmascarado en los VO y DTO, y logs solo con el código del reembolso.
- **Alternativas:** 403 al no dueño (revela que el id existe, y los ids son secuenciales); mostrar el documento completo al dueño (no lo necesita).
- **Por qué:** Ley 1581 (minimización) y Res. 1995 (reserva de la historia clínica).
- **Consecuencias:** los datos quedan en claro en la BD (R6).

### ADR-012 Carga de 4.1 con reembolsos ya liquidados
- **Alternativas:** cargar solo asegurados y tarifas (la app de hoy no puede re-radicar en fechas pasadas) o cargar los 8 con el resultado del oráculo y el deducible actualizado.
- **Decisión:** la segunda, en `V3`.
- **Por qué:** así GET, revisión de RE-7107, pago y el rechazo del CUFE de RE-7103 se pueden demostrar en vivo, y las pruebas unitarias reproducen la radicación en orden.

### ADR-013 Dinero
- **Decisión:** `BigDecimal` con escala 0 y `RoundingMode.HALF_UP` en cada componente, `DECIMAL(14,0)`.
- **Alternativas:** `long` (simple, pero el porcentaje necesita decimales intermedios) o `double` (prohibido para dinero).

### ADR-014 Banco: puerto, dos adaptadores y prueba de contrato
- **Alternativas:**
  - (a) Solo un simulador en memoria: no hay consumo HTTP que probar.
  - (b) WireMock o MockWebServer: librería extra.
  - (c) Adaptador WebClient real + adaptador simulado (`banco.modo`), con una prueba de contrato que usa un stub de Reactor Netty `HttpServer` (ya viene con WebFlux).
- **Decisión:** (c).
- **Por qué:** el enunciado pide "simúlalo" **y** una prueba de contrato del consumo. No se agregan dependencias.

### ADR-015 Lo que no se usa
- **Redis:** la idempotencia y los locks viven en MySQL (ADR-007, ADR-009) y el GET es por PK, así que no necesita caché.
- **RabbitMQ:** el outbox en tabla basta (ADR-005).
- **Resilience4j / circuit breaker:** el procesador ya aísla el banco del usuario y reintenta por ciclo; un breaker no cambia el resultado.
- **Spring Security:** ADR-004.

### ADR-016 Ids
- **Decisión:** `BIGINT AUTO_INCREMENT` empezando en 7101. La API muestra `RE-<id>` y el mapper lo parsea.
- **Alternativas:** una columna código aparte (doble fuente) o UUID (no coincide con el formato del enunciado).
- **Consecuencias:** los ids son enumerables, mitigado con 404 al no dueño (ADR-011).

### ADR-017 snake_case explícito
- **Decisión:** `@JsonProperty` en cada DTO.
- **Alternativa:** la estrategia global de Jackson, que no aplica en `WebTestClient.bindToController` y haría que las pruebas no reflejen el contrato.

### ADR-018 Paquetes por agregado
- **Decisión:** `asegurado`, `tarifa`, `reembolso`, `pago` y `usuario` con el mismo nombre en cada capa (criterios §1). Facilita la GUIA-EXTENSION.

### ADR-019 Medición de carga
- **Alternativas:** k6 o JMeter (instalación extra) o un cliente Java con WebClient ejecutado por `JavaExec`.
- **Decisión:** el cliente Java, a 6 req/s durante 60 s sobre POST, más un GET a 20/s.
- **Consecuencias:** mide una máquina local, no producción (R10).

### ADR-020 Pool de conexiones
- **Decisión:** `spring.r2dbc.pool.max-size=10` por pod. Con 10 pods quedan 100 conexiones, el límite de la BD.
- **Por qué:** en el incidente, 10 pods × 15 = 150 > 100 provocó 2.210 rechazos.

### ADR-021 Alcance confirmado por Santiago (ronda única de preguntas, 19:52)
- **Tema:** alcance
- **Decisión:**
  1. `/revisar todo` corto y en paralelo con la documentación. INCIDENTE.md se empieza desde T-03, a partir de ANALISIS §10.
  2. Simulador del banco sin fallas al azar por defecto. La tasa de 503 configurable queda **(si sobra tiempo)**. Las fallas se cubren en las pruebas unitarias y en la de contrato.
  3. La migración V3 carga RE-7101 a RE-7108 ya liquidados (S-10).
  4. 404 cuando un asegurado consulta un reembolso ajeno. Documento y cuenta enmascarados para todos, incluido el dueño (S-08). El diagnóstico lo ven el dueño y los auditores.
- **Alternativas descartadas:** flujo secuencial completo (no cabe en 120 min); simulador con fallas desde el inicio (+10 min); base vacía; 403 con datos completos para el dueño.
- **Por qué:** dejan la mayor parte del tiempo para la Parte 1 y la 2, y reducen la exposición de datos sensibles (Ley 1581).

### ADR-022 Ajustes de implementación en T-04 a T-06 (desarrollador, 20:17)
- **Tema:** diseño
- **Decisión:**
  1. La identidad (`X-Usuario`) se resuelve con un `HandlerMethodArgumentResolver` de `Usuario` (`infrastructure/security/UsuarioArgumentResolver`, registrado en `WebConfig`) que va como **primer parámetro** de cada endpoint. Así el 401 gana a los 400 de encabezados obligatorios y del body (defecto reportado por el tester sobre T-04).
  2. `@Size(max = 100)` sobre `Idempotency-Key` activa la validación de método de Spring 6.1+: los errores del body llegan como `HandlerMethodValidationException`, no como `WebExchangeBindException`. `TecnicoExceptionHandler` la traduce al mismo 400 con `errores[].campo`.
  3. `Reembolso.resolverRevision(ResolucionRevision, Asegurado)` recibe el asegurado bloqueado en lugar de un `Function<BigDecimal, Liquidacion>` (PLAN T-06), porque aprobar debe devolver también el asegurado con el deducible sumado. Devuelve `RevisionResuelta(reembolso, Optional<Asegurado>)`. La lógica de aprobar/negar vive en `ResolucionRevision.aplicarA` (paquete) para que `Reembolso` no pase de 10 métodos.
  4. En la revisión aprobada, si el servicio ya no cae en ninguna vigencia del asegurado: 422 `FUERA_DE_VIGENCIA`.
  5. El GET muestra siempre el bloque `pago` con `cuenta_destino` enmascarada y `tipo_cuenta` (criterio de T-05 sobre RE-7102); `referencia_cliente` solo si hay valor a pagar.
  6. `referenciaCliente()` y `requierePago()` de `Reembolso` se adelantaron de T-07 a T-05 porque el GET los usa.
- **Por qué:** cumplir la tabla de códigos de ANALISIS (401 antes que 400) y los límites de tamaño de CRITERIOS §9 sin cambiar el contrato.

### ADR-023 Ajustes de implementación en T-07 (desarrollador, 20:27)
- **Tema:** diseño
- **Decisión:**
  1. En lugar de `marcarEnviado`, `conciliar` y `rechazarPago` en `Reembolso` (PLAN T-07), la respuesta del banco produce un `CambioPago(estado, pago)` (`ResultadoEnvio.cambioPago()`, `TransferenciaConsultada.cambioPago(pagoActual)`) y `CambioPago.aplicarA(reembolso)` exige `pago_en_proceso` (si no, `ConflictoException`) y devuelve la copia. Mismo patrón que `ResolucionRevision` (ADR-022): `Reembolso` ya tenía 10 métodos.
  2. `ProcesarPagosPendientesUseCase` **no** lleva `@Transactional`, a propósito: nunca se llama al banco dentro de una transacción de BD (ADR-005). Cada reembolso se guarda solo, con su `@Version`.
  3. Además de `PasarelaNoDisponibleException` (WARN), cualquier otro error de un reembolso (p. ej. conflicto de versión con otro pod) se registra en ERROR y el lote sigue con el siguiente; el siguiente ciclo lo reintenta con la misma referencia.
  4. El adaptador del banco se elige con `@ConditionalOnProperty(banco.modo)` en `BancoConfig` (`simulado` por defecto, `http`). `BancoCordilleraHttpAdapter` recibe el `WebClient` y el timeout por constructor, para que la prueba de contrato lo apunte a un stub.
  5. Respuestas del banco distintas de 202/422 (POST) o 2xx (GET), un estado desconocido o un JSON ilegible se tratan como banco no disponible (reintento), no como rechazo.
  6. Si el GET de conciliación no devuelve transferencias, el reembolso queda igual (se vuelve a consultar). Se usa la primera transferencia de la lista: con la referencia única (RN-15) el banco tiene a lo sumo una.
- **Por qué:** límites de CRITERIOS §9, RN-15/RN-16 (nunca duplicar y nunca bloquear la decisión por el banco) y probar el adaptador sin librerías nuevas.
