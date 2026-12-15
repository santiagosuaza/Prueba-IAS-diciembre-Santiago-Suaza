# Registro de decisiones — DS-BE-20261119-a8nv
Inicio: 19:37 (2026-12-14) · Fin de la Parte 1: 20:26 (3 endpoints con sus pruebas en verde, commit `9537d81`) · Fin: _pendiente_

Rutas de código relativas a `prueba/src/main/java/com/ias/prueba/` y de pruebas a `prueba/src/test/java/com/ias/prueba/`, salvo que se indique otra cosa. Los commits se pueden ver con `git show <hash>`.

## Supuestos

| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|
| S-01 | El CUFE se acepta con 16 a 96 caracteres hexadecimales y se guarda en minúsculas. | Los datos de 4.1 traen el CUFE abreviado a 16 caracteres y el glosario dice 96. Sin esto no se podrían cargar. | Se cambia la validación a exactamente 96 en `Cufe.java` y en el DTO. |
| S-02 | La fecha de radicación la pone el servidor (reloj de Bogotá); no viene en el cuerpo. | Así el cliente no puede "adelantar" el plazo de 90 días. Las pruebas fijan el reloj en la fecha de 4.1. | Se agrega el campo al cuerpo y se valida contra el reloj. |
| S-03 | Orden de validación: factura repetida → plazo → vigencia → tarifa → cobertura del plan. | Es el orden en que el enunciado las enumera; plazo y vigencia no dependen del tarifario. | Cambia el motivo cuando un caso incumple dos reglas (se reordena la lista en `ReglasRadicacionConfig`). |
| S-04 | Hay "renovación sin interrupción" cuando `deducible_consumido_anterior` está informado. La vigencia anterior es [inicio − 1 año, inicio − 1 día]. | Es lo que dice la nota de la tabla de asegurados de 4.1. | Se agregan columnas con la renovación y las fechas de la vigencia anterior. |
| S-05 | Un reembolso `negado` muestra los cuatro valores en 0; uno `en_revision` los muestra en `null`. | Un 0 en revisión se leería como "no se paga", y el valor aún no está fijado. | Solo cambia el mapper REST. |
| S-06 | `motivo` es un código estable (`cubierto`, `fuera_de_plazo`, `fuera_de_vigencia`, `servicio_no_cubierto`, `cups_sin_tarifa`). En la revisión se guarda el texto del auditor. | La app puede traducirlo y las pruebas lo comparan sin ambigüedad. | Se traducen a texto en el mapper. |
| S-07 | Un reenvío con la misma `Idempotency-Key` responde 200 con el reembolso original. La misma clave con otra factura responde 409. La clave es por asegurado. | Es la semántica habitual de idempotencia y la app necesita la respuesta original. | Cambia el código HTTP del reenvío (201) en el controller. |
| S-08 | Documento y cuenta salen enmascarados (últimos 4 dígitos) para **todos**, también para el dueño y el auditor. | Minimización de datos (Ley 1581); la consulta no necesita el número completo. | Se muestra completo a esos roles en `DetalleReembolsoRestMapper`. |
| S-09 | Un asegurado que consulta un reembolso ajeno recibe 404, no 403. | Los códigos `RE-` son consecutivos: un 403 confirmaría que el reembolso existe. | Cambia la excepción en `Usuario.exigirPuedeConsultar`. |
| S-10 | Los 8 reembolsos de 4.1 se cargan **ya liquidados** según el oráculo, con el deducible consumido actualizado. | "carga los datos de 4.1". Hoy (2026-12-14) la app no podría radicarlos en su fecha, y así se demuestran GET, revisión y pago en vivo. | Se cargan solo asegurados y tarifas (se quita `V3`). |
| S-11 | La revisión aprobada no vuelve a validar la cobertura del plan; sí verifica que el servicio caiga en una vigencia (si no, 422). | Los CUPS en revisión no tienen tipo de servicio en el tarifario; plazo y vigencia ya se validaron al radicar. | Se agrega una regla en `ResolucionRevision`. |
| S-12 | Hacia el banco: `documento_titular` sin el tipo (`1036654128`), `tipo_cuenta` `ahorros` o `corriente`, `valor` entero. | El contrato del banco no da el formato. | Solo cambia `BancoCordilleraMapper`. |
| S-13 | Un 422 `datos_invalidos` del banco deja el reembolso en `pago_rechazado` con ese motivo, para gestión manual. | Reintentar no corrige datos inválidos. | Se agrega un estado o un flujo de corrección. |
| S-14 | `X-Usuario` tiene la forma `rol:codigo`, con rol `asegurado`, `auditor` u `operaciones`. Cualquier otra forma responde 401. | Son los ejemplos del enunciado. | Cambia el patrón en `Usuario.desdeEncabezado`. |
| S-15 | El dinero son pesos enteros (`DECIMAL(14,0)`, `BigDecimal` escala 0) y cada componente se redondea al peso con HALF_UP. | "Cada valor se redondea al peso más cercano". | Cambia la escala en `Liquidacion`. |
| S-16 | El ritmo del procesador de pagos es por instancia (pod). | Prueba de 2 horas con un solo proceso. | Hace falta un limitador compartido o un líder (riesgo R5). |

## Decisiones

La numeración D-01 a D-23 corresponde a los ADR-001 a ADR-023 del registro de trabajo [docs/DECISIONES.md](docs/DECISIONES.md). D-24 y D-25 salen de la revisión de código ([docs/REVISION.md](docs/REVISION.md)).

### D-01 Pruebas unitarias por capa, sin levantar Spring ni la base
- **Tema:** pruebas
- **Contexto:** 120 minutos; el enunciado pide pruebas unitarias que corran con un solo comando.
- **Alternativas consideradas:**
  - `@SpringBootTest` + Testcontainers con MySQL real: prueba SQL y bloqueos de verdad, pero es lento (contenedor por ejecución) y frágil en 2 h.
  - Pruebas unitarias con Mockito, `StepVerifier` y `WebTestClient.bindToController`: rápidas y deterministas, pero no prueban SQL.
- **Decisión:** unitarias por capa. La prueba de contrato del banco sí levanta un servidor HTTP real en memoria (D-14).
- **Por qué:** con 2 h, la prioridad es cubrir las reglas de negocio (oráculo de 4.1) y que la suite corra en segundos.
- **Consecuencias y trade-offs:** las consultas SQL, el `FOR UPDATE`, las restricciones y Flyway no se prueban de forma automática (riesgo R7). Se compensó con verificación manual contra MySQL y con la medición de carga.
- **Dónde se ve:** `prueba/src/test/java/…` (ninguna clase usa `@SpringBootTest`); [docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md).

### D-02 Mappers manuales, sin MapStruct
- **Tema:** diseño
- **Contexto:** hay que traducir DTO ↔ dominio ↔ entidad en tres capas.
- **Alternativas consideradas:** MapStruct (menos código, pero genera código que un junior no ve y tiene reglas implícitas); mappers manuales estáticos (más líneas, explícitos).
- **Decisión:** mappers manuales sin lógica de negocio.
- **Por qué:** lo mantendrán desarrolladores recién vinculados; un mapper manual se lee y se depura sin conocer el generador.
- **Consecuencias y trade-offs:** más código repetitivo; cada campo nuevo se agrega a mano (y su prueba lo detecta).
- **Dónde se ve:** `ReembolsoRestMapper`, `DetalleReembolsoRestMapper`, `ReembolsoPersistenceMapper`, `AseguradoPersistenceMapper`, `BancoCordilleraMapper`.

### D-03 Stack: Java 21, Spring Boot 4, WebFlux, R2DBC, MySQL 8.4 y Flyway
- **Tema:** stack
- **Contexto:** pico de 6 radicaciones/s en diciembre y un banco con p99 de 6 s; el entorno de la prueba trae MySQL en Docker.
- **Alternativas consideradas:** Spring MVC + JPA (conocido, pero un hilo bloqueado por cada llamada lenta); WebFlux + R2DBC (no bloqueante, con más curva de aprendizaje).
- **Decisión:** WebFlux + Spring Data R2DBC (`r2dbc-mysql`) + MySQL 8.4; Flyway migra por JDBC al arrancar; Gradle Wrapper.
- **Por qué:** un modelo no bloqueante no amarra hilos esperando la red ni la base, y es el stack preparado para la prueba.
- **Consecuencias y trade-offs:** R2DBC no maneja relaciones, así que los agregados se arman en el adaptador. Flyway necesita además el driver JDBC.
- **Dónde se ve:** `prueba/build.gradle`, `prueba/src/main/resources/application.yml`.

### D-04 Autenticación simulada con `X-Usuario`, sin login ni JWT
- **Tema:** seguridad
- **Contexto:** el enunciado define "autenticación simulada: cada petición trae el encabezado X-Usuario" y no espera "integración con proveedores reales de autenticación; más endpoints". La preferencia habitual del equipo es un login con JWT.
- **Alternativas consideradas:**
  - Login + JWT HS256: más seguro, pero contradice el contrato, agrega un endpoint y obliga a cambiar la app.
  - Spring Security con un filtro que lea `X-Usuario`: más piezas sin beneficio, porque el encabezado igual se puede falsificar.
  - Leer `X-Usuario` en la frontera y autorizar en el dominio.
- **Decisión:** la tercera. Sin dependencias de Spring Security.
- **Por qué:** el enunciado manda. Las reglas de acceso quedan en el dominio, se prueban sin framework y siguen sirviendo cuando cambie la fuente de identidad.
- **Consecuencias y trade-offs:** cualquiera puede falsificar el encabezado (riesgo R2). En producción la identidad vendría de un gateway o un proveedor de identidad (JWT validado) y solo cambiaría `UsuarioHeaderMapper`.
- **Dónde se ve:** `domain/model/usuario/Usuario.java`, `infrastructure/security/UsuarioArgumentResolver.java`, `UsuarioHeaderMapper.java`; `UsuarioTest`.

### D-05 El POST decide y guarda; el pago lo hace después un procesador programado
- **Tema:** arquitectura
- **Contexto:** el banco tiene p99 de 6 s, ~2 % de 503 o sin respuesta en 15 s, un máximo de 5 peticiones/s y mantenimiento los domingos. La app espera 5 s. El pico de diciembre es 6 radicaciones/s. El incidente del 1 de octubre pagó dos veces por enviar la transferencia dentro de la transacción.
- **Alternativas consideradas:**
  - Llamar al banco en el POST después del commit: p95 por encima de 3 s, 429 en el pico y respuestas perdidas cuando la app corta a los 5 s.
  - RabbitMQ con un consumidor: robusto, pero agrega infraestructura que nadie pidió.
  - La tabla `reembolso` como bandeja de salida: el POST deja `pago_en_proceso` y un proceso programado envía y concilia.
- **Decisión:** la tercera.
- **Por qué:** cumple literalmente "si el banco no está disponible, el reembolso se decide igual y queda en pago_en_proceso", respeta el límite del banco y garantiza que ningún efecto externo ocurra dentro de una transacción.
- **Consecuencias y trade-offs:** el pago no sale en la misma petición (el banco igual procesa al día hábil siguiente). Con varios pods, cada uno ajusta su ritmo (riesgo R5). El backlog del pico tarda horas en vaciarse (riesgo R4).
- **Dónde se ve:** `application/usecase/pago/ProcesarPagosPendientesUseCase.java`, `infrastructure/entrypoints/scheduler/ProcesadorPagosScheduler.java`, `application.yml` (`banco.intervalo: 10s`, `banco.lote: 20`, `banco.pausa-entre-pagos: 400ms`); `ProcesarPagosPendientesUseCaseTest`; commit `266febe`.

### D-06 `referencia_cliente` fija (`"RE" + id`) como garantía de pago único
- **Tema:** datos
- **Contexto:** el banco recuerda la `Idempotency-Key` solo 24 h, pero rechaza una `referencia_cliente` repetida de cualquier fecha. La app reintenta hasta 7 días.
- **Alternativas consideradas:**
  - Una `Idempotency-Key` aleatoria por intento: es exactamente la causa del incidente.
  - Una `Idempotency-Key` estable: sola no alcanza, porque el banco la olvida a las 24 h.
  - Una referencia derivada del reembolso, enviada también como `Idempotency-Key`; un 422 `referencia_repetida` se trata como "ya enviado" y se concilia con el GET.
- **Decisión:** la tercera: `RE7103` para RE-7103 (alfanumérica, sin guiones, ≤ 20 caracteres).
- **Por qué:** la unicidad la garantiza el banco para siempre. Un timeout o un 503 se reintentan sin riesgo, y las transferencias creadas pese al 503 se descubren con el GET.
- **Consecuencias y trade-offs:** si un pago se rechaza (cuenta embargada), reintentarlo con otra cuenta exige una referencia nueva (fuera de alcance, riesgo R14).
- **Dónde se ve:** `Reembolso.referenciaCliente()`, `BancoCordilleraHttpAdapter.enviar`; `ProcesarPagosPendientesUseCaseTest.dadoRe7103_cuandoSeEnviaDosVeces_entoncesLaReferenciaEsRE7103EnAmbosIntentos`.

### D-07 Idempotencia de la app en MySQL, no en Redis
- **Tema:** datos
- **Contexto:** la app reenvía con la misma `Idempotency-Key` hasta 7 días después.
- **Alternativas consideradas:** Redis `SET NX` con vencimiento (rápido, pero queda fuera de la transacción del reembolso, vence y es otra pieza que puede caerse); columna `idempotency_key` en la fila del reembolso con `UNIQUE (asegurado, idempotency_key)`.
- **Decisión:** MySQL.
- **Por qué:** la respuesta guardada es el propio reembolso, se crea en la misma transacción y no vence.
- **Consecuencias y trade-offs:** un índice más en una tabla de 4,2 M filas, con un costo de escritura menor.
- **Dónde se ve:** `uk_reembolso_idem` en `prueba/src/main/resources/db/migration/V1__crear_tablas.sql`; `RadicarReembolsoUseCase.radicarUnaVez`; `RadicarReembolsoUseCaseTest`.

### D-08 CUFE en minúsculas, `UNIQUE` y búsqueda por igualdad
- **Tema:** rendimiento
- **Contexto:** en el incidente, `WHERE LOWER(cufe) = LOWER(:cufe)` recorría 4,18 M filas por radicación y el índice creado no se usaba.
- **Alternativas consideradas:**
  - Índice funcional `((LOWER(cufe)))` de MySQL 8: arregla la lectura, pero deja datos mixtos y depende de que todos escriban la consulta igual.
  - Collation que no distingue mayúsculas: implícito y fácil de romper sin darse cuenta.
  - Normalizar en el dominio + `CHECK (cufe = LOWER(cufe))` + `UNIQUE (cufe)`.
- **Decisión:** normalizar. La columna usa `ascii_bin`: con la collation del servidor (`utf8mb4_unicode_ci`) el CHECK siempre era verdadero; se comprobó a mano.
- **Por qué:** búsqueda por igualdad sobre el índice único, y la base impide el duplicado aun en una carrera.
- **Consecuencias y trade-offs:** el histórico (18 % en mayúsculas) exige un `UPDATE … LOWER(cufe)` y depurar duplicados antes del `UNIQUE` (riesgo R9).
- **Dónde se ve:** `domain/model/reembolso/Cufe.java`, `V1__crear_tablas.sql`, `ReembolsoR2dbcRepository.findByCufe`; `CufeTest`; [INCIDENTE.md](INCIDENTE.md) §5.

### D-09 Deducible concurrente: `SELECT … FOR UPDATE` sobre el asegurado
- **Tema:** datos
- **Contexto:** la app 5.2 envía en paralelo las facturas del mismo asegurado; el saldo de deducible se lee y luego se escribe.
- **Alternativas consideradas:** bloqueo optimista con `@Version` (con contención esperada daría 409 a la app); `UPDATE` condicional (no alcanza: el valor a aplicar depende del saldo leído); bloqueo en Redis (infraestructura extra); `FOR UPDATE` en la transacción del caso de uso.
- **Decisión:** `FOR UPDATE`, con `CHECK` en la base y la invariante del dominio como respaldo.
- **Por qué:** solo serializa al mismo asegurado, la transacción es corta (sin llamadas externas) y es fácil de explicar.
- **Consecuencias y trade-offs:** las radicaciones del mismo asegurado esperan su turno (milisegundos; se ve en el p99 de la medición).
- **Dónde se ve:** `AseguradoR2dbcRepository.buscarParaActualizar`, `ck_asegurado_deducible` en V1, `Asegurado.java`; prueba manual de concurrencia en [docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md) (caso 24).

### D-10 Reglas de radicación como Strategy; plan como enum con datos
- **Tema:** patrón
- **Contexto:** la radicación aplica cinco validaciones en orden, y vendrán reglas o planes nuevos.
- **Alternativas consideradas:** `if/else` en el caso de uso (complejidad alta y lógica fuera del dominio); una lista ordenada de reglas, cada una en su clase.
- **Decisión:** `EvaluadorRadicacion` con `ReglaPlazo`, `ReglaVigencia`, `ReglaTarifa` y `ReglaCoberturaPlan`, armado en `ReglasRadicacionConfig`. `Plan` es un enum con deducible, porcentaje de coaseguro y tipos cubiertos.
- **Por qué:** una regla por clase se prueba aislada; una regla o un plan nuevo no tocan los existentes.
- **Consecuencias y trade-offs:** más clases pequeñas; el orden queda en un solo lugar.
- **Dónde se ve:** `domain/model/reembolso/reglas/`, `infrastructure/config/ReglasRadicacionConfig.java`; `ReglasRadicacionTest`, `EvaluadorRadicacionTest`.

### D-11 Visibilidad de datos sensibles por rol
- **Tema:** seguridad
- **Contexto:** Ley 1581 de 2012 y Resolución 1995 de 1999 (§6): el diagnóstico solo lo ven el auditor y el dueño; nada sensible en los registros.
- **Alternativas consideradas:** 403 al no dueño (revela que el id existe); mostrar el documento completo al dueño (no lo necesita); enmascarar solo para operaciones.
- **Decisión:** diagnóstico solo para auditor y dueño; documento y cuenta enmascarados para todos (S-08); 404 al no dueño (S-09); `toString` enmascarado en objetos de valor y DTO; los logs solo llevan el código del reembolso.
- **Por qué:** minimización de datos y reserva de la historia clínica.
- **Consecuencias y trade-offs:** los datos siguen en claro en la base (riesgo R6).
- **Dónde se ve:** `Usuario.puedeVerDiagnostico`, `DetalleReembolsoRestMapper`, `Enmascarador`; `DetalleReembolsoRestMapperTest`, `DatosSensiblesToStringTest`; commit `0c98ba0`.

### D-12 Carga de 4.1 con los 8 reembolsos ya liquidados
- **Tema:** datos
- **Contexto:** "carga los datos de 4.1"; hoy no se pueden radicar en su fecha original.
- **Alternativas consideradas:** cargar solo asegurados y tarifas; cargar también los 8 reembolsos con el resultado del oráculo y el deducible actualizado.
- **Decisión:** la segunda, en una migración aparte.
- **Por qué:** permite demostrar en vivo el GET, la revisión de RE-7107, el pago y el rechazo del CUFE de RE-7103. Las pruebas unitarias reproducen la radicación en orden por separado.
- **Consecuencias y trade-offs:** la migración V3 debe coincidir con el oráculo; se verificó con SQL.
- **Dónde se ve:** `prueba/src/main/resources/db/migration/V2__datos_iniciales.sql`, `V3__reembolsos_de_ejemplo.sql`; commit `54ac094`.

### D-13 Dinero en `BigDecimal` escala 0, redondeo HALF_UP por componente
- **Tema:** diseño
- **Contexto:** "Cada valor se redondea al peso más cercano".
- **Alternativas consideradas:** `long` (simple, pero el porcentaje necesita decimales intermedios); `double` (errores de representación, inaceptable para dinero); `BigDecimal`.
- **Decisión:** `BigDecimal` escala 0 y `RoundingMode.HALF_UP` en cada componente; `DECIMAL(14,0)` en la base.
- **Por qué:** cálculo exacto y redondeo explícito.
- **Consecuencias y trade-offs:** más verboso que `long`.
- **Dónde se ve:** `domain/model/reembolso/Liquidacion.java`; `LiquidacionTest` (123.457 × 10 % = 12.346).

### D-14 Banco: un puerto, dos adaptadores y prueba de contrato con un servidor en memoria
- **Tema:** arquitectura
- **Contexto:** el enunciado pide "simúlalo" **y** "una prueba de contrato del consumo de la API de pagos".
- **Alternativas consideradas:** solo un simulador en memoria (no hay consumo HTTP que probar); WireMock o MockWebServer (librería extra); adaptador `WebClient` real + adaptador simulado, con la prueba de contrato sobre un `HttpServer` de Reactor Netty (ya viene con WebFlux).
- **Decisión:** la tercera. `banco.modo: simulado` por defecto; `http` usa el adaptador real.
- **Por qué:** cumple las dos exigencias sin dependencias nuevas.
- **Consecuencias y trade-offs:** el contrato lo escribimos nosotros a partir del enunciado; no es un contrato publicado por el banco (riesgo R16).
- **Dónde se ve:** `domain/model/pago/gateways/BancoPagosGateway.java`, `BancoCordilleraHttpAdapter`, `BancoCordilleraSimuladoAdapter`, `infrastructure/config/BancoConfig.java`; `BancoCordilleraHttpAdapterContratoTest` (15 pruebas); commit `f681436`.

### D-15 Lo que decidí no usar: Redis, RabbitMQ, Resilience4j, Spring Security
- **Tema:** otro (lo que no se hace)
- **Contexto:** el entorno trae Redis y RabbitMQ disponibles.
- **Alternativas consideradas:** usarlos "porque están"; no usarlos si no resuelven un problema concreto.
- **Decisión:** no usarlos. Redis: la idempotencia y los bloqueos viven en MySQL (D-07, D-09) y el GET es por clave primaria. RabbitMQ: la bandeja de salida en tabla basta (D-05). Resilience4j/circuit breaker: el procesador ya aísla al usuario del banco y reintenta por ciclo. Spring Security: D-04.
- **Por qué:** cada pieza extra es algo más que puede fallar y que un junior debe aprender.
- **Consecuencias y trade-offs:** con varios pods hará falta un limitador compartido (riesgo R5).
- **Dónde se ve:** `prueba/build.gradle` (sin esas dependencias).

### D-16 Id numérico desde 7101 y código `RE-<id>` en la API
- **Tema:** datos
- **Contexto:** el enunciado usa códigos `RE-7101`…
- **Alternativas consideradas:** columna de código aparte (dos fuentes de verdad); UUID (no coincide con el formato del enunciado); `BIGINT AUTO_INCREMENT` y el código derivado.
- **Decisión:** la tercera; el mapper convierte `RE-7102` ↔ 7102 y un código mal formado responde 404.
- **Por qué:** una sola fuente y búsqueda por clave primaria.
- **Consecuencias y trade-offs:** los ids son adivinables; se mitiga con el 404 al no dueño (D-11).
- **Dónde se ve:** `AUTO_INCREMENT = 7101` en V1, `Reembolso.codigo()`, `ReembolsoRestMapper.aId`; `ReembolsoRestMapperTest`.

### D-17 JSON en snake_case con `@JsonProperty` explícito
- **Tema:** diseño
- **Contexto:** el contrato usa `valor_reconocido`, `nit_prestador`…
- **Alternativas consideradas:** estrategia global de Jackson (no aplica en `WebTestClient.bindToController`, así que las pruebas no verían el contrato real); `@JsonProperty` en cada campo.
- **Decisión:** `@JsonProperty` explícito en cada DTO.
- **Por qué:** lo que se prueba es exactamente lo que se publica.
- **Consecuencias y trade-offs:** un poco más de texto por DTO.
- **Dónde se ve:** `infrastructure/entrypoints/web/reembolso/dto/`, `bancocordillera/dto/`.

### D-18 Paquetes por agregado en cada capa
- **Tema:** arquitectura
- **Contexto:** lo mantendrán desarrolladores nuevos.
- **Alternativas consideradas:** paquetes por tipo técnico (todos los controllers juntos); por agregado (`asegurado`, `tarifa`, `reembolso`, `pago`, `usuario`) dentro de cada capa hexagonal.
- **Decisión:** por agregado.
- **Por qué:** quien busca "reembolso" encuentra su modelo, su puerto, su adaptador y su controller con el mismo nombre de paquete; facilita la [GUIA-EXTENSION.md](GUIA-EXTENSION.md).
- **Consecuencias y trade-offs:** algunos paquetes quedan con pocas clases.
- **Dónde se ve:** `domain/model/<agregado>`, `application/usecase/<agregado>`, `infrastructure/...`.

### D-19 Medición de carga con un cliente Java propio
- **Tema:** pruebas
- **Contexto:** §7 pide al menos una verificación no funcional; §6 fija 6 radicaciones/s y p95 de 3 s.
- **Alternativas consideradas:** k6 o JMeter (instalación extra en la máquina del evaluador); un cliente Java con `WebClient` ejecutado como tarea Gradle.
- **Decisión:** el cliente Java (`medirRadicacion`): POST a 6/s durante 60 s y GET a 20/s durante 30 s, con llegada abierta.
- **Por qué:** corre con el mismo wrapper de Gradle, sin instalar nada.
- **Consecuencias y trade-offs:** mide una máquina local con una base pequeña, no producción (riesgo R10).
- **Dónde se ve:** `prueba/src/test/java/com/ias/prueba/carga/MedicionRadicacion.java`, tarea `medirRadicacion` en `prueba/build.gradle`, [docs/evidencia/medicion-radicacion.txt](docs/evidencia/medicion-radicacion.txt); commit `ac38e54`.

### D-20 Pool de 10 conexiones por pod
- **Tema:** operación
- **Contexto:** en el incidente, 10 pods × 15 conexiones = 150 contra un límite de 100 produjo 2.210 conexiones rechazadas.
- **Alternativas consideradas:** dejar el valor por defecto del pool; calcularlo a partir del límite de la base.
- **Decisión:** `spring.r2dbc.pool.max-size: 10`; con 10 pods quedan 100 conexiones.
- **Por qué:** pods × pool ≤ conexiones de la base.
- **Consecuencias y trade-offs:** si se escala por encima de 10 pods hay que bajar el pool (riesgo R11).
- **Dónde se ve:** `prueba/src/main/resources/application.yml`.

### D-21 Alcance de la sesión
- **Tema:** proceso
- **Contexto:** 120 minutos para tres partes y la documentación.
- **Alternativas consideradas:** flujo secuencial completo (no cabe); simulador del banco con fallas aleatorias desde el inicio (+10 min); base vacía; 403 con datos completos al dueño.
- **Decisión:** revisión corta en paralelo con la documentación; postmortem empezado temprano; simulador del banco sin fallas al azar (las fallas se cubren en pruebas unitarias y de contrato); V3 con los 8 reembolsos; 404 al no dueño y datos enmascarados para todos.
- **Por qué:** deja la mayor parte del tiempo para las Partes 1 y 2 y reduce la exposición de datos.
- **Consecuencias y trade-offs:** el simulador no reproduce el 2 % de fallas del banco en una ejecución local.
- **Dónde se ve:** `BancoCordilleraSimuladoAdapter`, `V3__reembolsos_de_ejemplo.sql`.

### D-22 Ajustes de implementación de los endpoints
- **Tema:** diseño
- **Contexto:** un defecto encontrado en pruebas: sin `X-Usuario` y con el cuerpo inválido respondía 400 en vez de 401.
- **Alternativas consideradas:** leer `X-Usuario` dentro de cada método (el 400 de validación gana); un resolvedor de argumentos `Usuario` como primer parámetro.
- **Decisión:** `UsuarioArgumentResolver` registrado en `WebConfig`, primer parámetro de cada endpoint. Además: los errores de validación de método (`HandlerMethodValidationException`) salen con el mismo 400 por campo; la revisión aprobada recibe el asegurado bloqueado y responde 422 `FUERA_DE_VIGENCIA` si el servicio ya no cae en una vigencia; el GET muestra siempre el bloque `pago` con la cuenta enmascarada.
- **Por qué:** cumplir la tabla de códigos (401 antes que 400) sin cambiar el contrato.
- **Consecuencias y trade-offs:** cada endpoint nuevo debe declarar `Usuario` primero (está en los errores típicos de la guía).
- **Dónde se ve:** `infrastructure/security/UsuarioArgumentResolver.java`, `TecnicoExceptionHandler`, `ResolucionRevision`; `ReembolsoControllerTest.dadoSinXUsuarioNiClaveYBodyInvalido_cuandoSeRadica_entonces401AntesQue400`; commit `f6b2e99`.

### D-23 Ajustes de implementación del pago
- **Tema:** diseño
- **Contexto:** la respuesta del banco cambia el estado del reembolso, y la clase `Reembolso` ya estaba en el límite de tamaño.
- **Alternativas consideradas:** tres métodos más en `Reembolso` (`marcarEnviado`, `conciliar`, `rechazarPago`); un objeto `CambioPago` producido por la respuesta del banco.
- **Decisión:** `CambioPago.aplicarA(reembolso)` exige `pago_en_proceso` (si no, 409) y devuelve la copia. El procesador no lleva `@Transactional` y guarda cada reembolso por separado con su versión. Un error en un reembolso no detiene el lote. Cualquier respuesta del banco distinta de 202/422 (o 2xx en el GET), un estado desconocido o un JSON ilegible cuentan como "banco no disponible" y se reintentan; nunca como rechazo. El adaptador se elige con `banco.modo`.
- **Por qué:** nunca duplicar y nunca bloquear la decisión por el banco (RN-15, RN-16), sin librerías nuevas.
- **Consecuencias y trade-offs:** un banco que responde mal de forma permanente deja el reembolso en `pago_en_proceso` indefinidamente (riesgo R4; hace falta una alerta).
- **Dónde se ve:** `domain/model/reembolso/CambioPago.java`, `ProcesarPagosPendientesUseCase`, `BancoConfig`; `CambioPagoPorRespuestaDelBancoTest`, `ProcesarPagosPendientesUseCaseTest`; commit `266febe`.

### D-24 Pagos pendientes ordenados por `id` (corrección de la revisión)
- **Tema:** rendimiento
- **Contexto:** la revisión encontró que `ORDER BY actualizado_en, id` no aprovechaba el índice `(estado, id)` y obligaba a ordenar todo el backlog en cada ciclo de 10 s.
- **Alternativas consideradas:** ordenar por `id` (usa el índice actual); un índice nuevo `(estado, actualizado_en, id)` en una migración V4 (conserva "el que lleva más tiempo sin cambios primero").
- **Decisión:** `ORDER BY id`; se verificó con `EXPLAIN` que usa el índice sin ordenar en memoria.
- **Por qué:** cero migraciones nuevas y lectura acotada a las primeras 20 filas del índice.
- **Consecuencias y trade-offs:** si 20 o más reembolsos antiguos quedan `en_proceso` en el banco (hasta 3 días hábiles), ocupan cada lote y los nuevos esperan (riesgo R17). La salida es el índice V4.
- **Dónde se ve:** `ReembolsoR2dbcRepository.findPagosPendientes`; commit `0934f7e`.

### D-25 La herramienta de medición escribe en la consola con `System.out`
- **Tema:** pruebas
- **Contexto:** la revisión (hallazgo m-4) señaló `System.out` en `MedicionRadicacion` y `Resultado`; en el servicio está prohibido.
- **Alternativas consideradas:** un logger SLF4J (consistente con el servicio, pero agrega formato de log, niveles y configuración a una salida que se lee y se copia como evidencia); `System.out` (salida limpia para pegar en el informe).
- **Decisión:** `System.out`, solo en la herramienta de consola.
- **Por qué:** es una utilidad que se ejecuta a mano con `medirRadicacion`, vive en `src/test` y no forma parte del servicio desplegado. No imprime datos sensibles: solo tiempos, códigos HTTP y el código del reembolso.
- **Consecuencias y trade-offs:** una excepción explícita a la regla de logs, aceptada por escrito en la revisión.
- **Dónde se ve:** `prueba/src/test/java/com/ias/prueba/carga/MedicionRadicacion.java`, `Resultado.java`; [docs/REVISION.md](docs/REVISION.md).

## Qué probé, qué no y por qué

| Qué | Cómo | Resultado |
|---|---|---|
| Reglas de negocio y oráculo de 4.1 (los 8 reembolsos en orden, deducible acumulado, vigencia anterior, plazo de 90 días, plan) | Pruebas unitarias del dominio (`EvaluadorRadicacionTest`, `ReglasRadicacionTest`, `LiquidacionTest`, `AseguradoTest`) | En verde |
| Rechazos: CUFE de RE-7103 en mayúsculas, radicar para otro, rol no permitido, encabezados y cuerpo inválidos | Pruebas de caso de uso, controller y manejadores de error | En verde |
| Acceso por rol y datos sensibles | `UsuarioTest`, `ReembolsoControllerTest`, `DetalleReembolsoRestMapperTest`, `DatosSensiblesToStringTest` | En verde |
| Pago una sola vez, banco caído, conciliación | `ProcesarPagosPendientesUseCaseTest`, `CambioPagoPorRespuestaDelBancoTest`, `BancoCordilleraSimuladoAdapterTest` | En verde |
| Contrato con el banco (POST y GET, 202, 422, 429/5xx, timeout, banco apagado) | `BancoCordilleraHttpAdapterContratoTest` con un servidor HTTP real en memoria | En verde |
| Migraciones, CHECK del CUFE, datos de 4.1, endpoints contra MySQL real, concurrencia del deducible | A mano con la app arriba y `curl` | Ver [docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md) |
| Rendimiento del endpoint más exigido | `medirRadicacion` a 6/s | POST p95 68 ms, GET p95 28 ms, 0 errores |

Total de la suite: **300 pruebas, 0 fallos, 0 omitidas** con `.\gradlew.bat test` (ver [README.md](README.md)).

**Lo que no probé y por qué:**
- **SQL, `FOR UPDATE`, restricciones y Flyway de forma automática:** se decidió no usar Testcontainers por tiempo (D-01). Se verificó a mano. Riesgo R7.
- **Adaptadores de persistencia del asegurado y de la tarifa** (`AseguradoPersistenceAdapter`, `TarifaPersistenceAdapter`): sin prueba unitaria propia, por tiempo (hallazgo m-2 de la revisión, aceptado). Son traducciones directas entidad ↔ dominio y quedan cubiertos por la verificación manual contra MySQL y por la medición. El adaptador del reembolso, que sí tiene lógica (carrera del CUFE), está probado.
- **Varios pods a la vez** (dos procesadores de pago, 10 × 10 conexiones): solo por análisis. Riesgos R5 y R11.
- **Volumen de 4,2 M filas:** la medición fue con una base pequeña. Riesgo R10.
- **Escaneo de vulnerabilidades de dependencias:** no se corrió. Riesgo R12.
- **El banco real:** no existe; el contrato se derivó del enunciado. Riesgo R16.

## Lo que dejé fuera y por qué

- **Login y JWT:** el enunciado define autenticación simulada y no quiere endpoints extra (D-04).
- **`GET /asegurados/{asegurado}/reembolsos`:** el enunciado pide documentarlo, no construirlo; está en [GUIA-EXTENSION.md](GUIA-EXTENSION.md).
- **Cifrado en reposo** de diagnóstico, documento y cuenta: no cabía en 2 h; riesgo R6.
- **Redis, RabbitMQ, Resilience4j:** no resolvían un problema concreto (D-15).
- **Calendario de días hábiles del banco:** el estado `en_proceso` simplemente se sigue conciliando.
- **Fallas aleatorias en el simulador del banco:** las fallas se cubren en pruebas (D-21).
- **Gestión de pagos rechazados** (actualizar la cuenta y reintentar): queda visible para operaciones en `pago_rechazado`; riesgo R14.

## Si tuviera más tiempo

1. Testcontainers con MySQL para los adaptadores R2DBC y una prueba automática de dos radicaciones simultáneas del mismo asegurado.
2. Índice `(estado, actualizado_en, id)` y orden por antigüedad de la última consulta (D-24).
3. Limitador de peticiones al banco compartido entre pods y alerta si un reembolso pasa más de 3 días hábiles en `pago_en_proceso`.
4. Cifrado de columna (AES-GCM) con la llave en un gestor de secretos y auditoría de quién consulta el diagnóstico.
5. Prueba de carga con 4,2 M filas y varios pods antes de diciembre.
6. Implementar la lista paginada siguiendo la guía.
7. OWASP dependency-check en el pipeline.
