# Registro de decisiones técnicas

> Una entrada por decisión relevante. Escribirla en el momento de decidir (no al final).

## ADR-001: Estilo de pruebas unitarias con Mockito (alineado al proyecto de referencia 937)
- **Contexto:** Tiempo limitado (2 h 15 min) y un estándar de pruebas ya usado en un proyecto real del equipo (`937-ohi_arl_cuentasmedicas-ms`), que conozco y puedo defender.
- **Decisión:** Pruebas unitarias por capa, sin levantar Spring ni BD:
  - Dominio: pruebas de creación y de reglas/invariantes, con builders de datos de prueba.
  - Casos de uso: `@ExtendWith(MockitoExtension.class)` + `@Mock` de los puertos + `@InjectMocks`; verificar resultado y `verify(..., times(n) / never())`.
  - Adaptadores: el repositorio/cliente se simula con `mock()` y se verifica la interacción (`ArgumentCaptor` cuando importa qué se envió).
  - Controllers: se instancian con `new` y un caso de uso simulado; se verifica el `ResponseEntity` (código y cuerpo).
  - Nombres en español `debe<Resultado>Cuando<Condicion>`; aserciones JUnit `Assertions`; `@ParameterizedTest` para reglas con varios casos.
- **Alternativas consideradas:** Integración con `@WebMvcTest`/MockMvc y `@DataJpaTest` + Testcontainers (más fiel, pero más lenta de escribir y depende de Docker en las pruebas).
- **Consecuencias:** Pruebas rápidas y aisladas, consistentes con el estándar del equipo. Deuda aceptada: no se validan en pruebas el mapeo JSON, la Bean Validation (400), la cadena de seguridad (401/403) ni el SQL/migraciones reales (ver R5 en `RIESGOS.md`).
- **Actualización (ADR-002):** nombres de prueba con patrón BDD `dado..._cuando..._entonces...` y comentarios `// Dado / // Cuando / // Entonces`; prohibidas las pruebas que solo usan `assertNotNull`.
- **Actualización (ADR-003, stack reactivo):** los `Mono`/`Flux` se verifican con `StepVerifier` (reactor-test). Los controllers se prueban con `WebTestClient.bindToController(new XController(casoDeUsoSimulado)).controllerAdvice(new GlobalExceptionHandler())`: sigue siendo `new` sin contexto Spring, pero además verifica JSON, 400 por Bean Validation y `ProblemDetail`. Los adaptadores simulan el `ReactiveCrudRepository`.

## ADR-002: Adopción de los criterios obligatorios de revisión
- **Contexto:** Se recibieron criterios obligatorios de revisión (arquitectura, controllers, casos de uso, dominio, persistencia, DTOs/mapeos, errores, null-safety, calidad/SOLID, pruebas, seguridad, build).
- **Decisión:** Se consolidan en `docs/CRITERIOS-REVISION.md` como fuente única, referenciada por agentes y skills, con un agente `revisor` (`/revisar`) que los verifica antes de dar una tarea por terminada. Concreciones:
  - Paquetes `domain / application / infrastructure` con `dto/in`, `dto/out` y `mapper/` separados.
  - **Mappers dedicados manuales** (no MapStruct): los criterios permiten "MapStruct o dedicados"; los manuales evitan el procesador de anotaciones y se explican en una línea.
  - `@JsonIgnoreProperties(ignoreUnknown = true)` explícito en DTOs de entrada (aunque Spring Boot ya lo hace por defecto, queda visible para la revisión).
  - Límites: método ≤ 30 líneas, complejidad ≤ 6, clase ≤ 10 métodos / ~150 líneas.
  - Nombres de prueba BDD en español (actualiza ADR-001).
- **Alternativas consideradas:** MapStruct (más automático, pero agrega procesador de anotaciones y "magia" que hay que explicar); Checkstyle/PMD para medir límites automáticamente (más tiempo de configuración; se verifica en revisión manual).
- **Consecuencias:** Más clases pequeñas (mappers, DTOs in/out) a cambio de cumplimiento verificable. Los límites de tamaño se revisan manualmente (sin herramienta automática).

## ADR-003: Stack reactivo Gradle + WebFlux + R2DBC
- **Contexto:** El proyecto base (`prueba/`, generado en start.spring.io) usa Gradle, Spring WebFlux y Spring Data R2DBC sobre MySQL 8.4. El kit estaba escrito para Maven + MVC + JPA.
- **Decisión:**
  - Build con **Gradle Wrapper** (`.\gradlew.bat build`). Paquete base `com.ias.prueba`.
  - Controllers WebFlux **anotados** (no router funcional: más fácil de leer y explicar) que devuelven `Mono`/`Flux`.
  - Persistencia con `ReactiveCrudRepository` y clases `@Table` en `infrastructure/persistence`. Sin JPA: no hay relaciones ni carga perezosa; las relaciones se resuelven con consultas explícitas.
  - **Flyway por JDBC** (`spring.flyway.url`, `spring-jdbc`, `mysql-connector-j`), porque Flyway no soporta R2DBC. Solo se usa al arrancar.
  - **Los puertos de dominio (`domain/port`) devuelven `Mono`/`Flux` de Reactor.** El modelo y las excepciones siguen siendo `java.*` puro. Reactor es una librería de tipos reactivos, no un framework de infraestructura.
  - `@Transactional` en el caso de uso sobre métodos que devuelven `Mono`/`Flux` (`R2dbcTransactionManager` autoconfigurado).
  - Regla dura: nada bloqueante en la cadena (`.block()`, `subscribe()` manual, JDBC, `Thread.sleep`).
  - Se quitó `spring-boot-starter-security-oauth2-authorization-server`: Spring Authorization Server solo funciona sobre Servlet (MVC) y en WebFlux se desactiva sin hacer nada. Se agregó `io.projectreactor:reactor-test` para `StepVerifier`.
- **Alternativas consideradas:** Puertos síncronos en el dominio (obligaría a bloquear o a envolver en `Mono.fromCallable` en cada adaptador: incoherente con WebFlux). Router funcional (`RouterFunction`): menos familiar y más difícil de explicar. Volver a MVC + JPA: más simple, pero el proyecto base ya es reactivo.
- **Consecuencias:** Mayor eficiencia con muchas conexiones concurrentes. Coste: curva de Reactor (errores como señales, sin `null`, depuración más difícil). El dominio depende de Reactor solo en las firmas de los puertos (se verifica con grep en la revisión).

---

> **Reto DD-FS-20261211-libz.** Desde aquí los ADR siguen la plantilla del Anexo F del enunciado. En T-09 cada ADR (incluidos ADR-001 a ADR-003, reescritos con Opciones) se copia a `docs/adr/ADR-NNN-<titulo>.md` con el mismo número, y este archivo queda como índice. Fecha de todos: 2026-12-14 08:55 (propuestos por el planificador, pendientes de que Santiago los confirme).

## ADR-004: `docs/adr/` es el registro oficial de decisiones; `docs/DECISIONES.md` queda como borrador e índice
Estado: aceptada · Etiquetas: operación · alcance
- **Problema:** el enunciado exige "un archivo por decisión" en `docs/adr/` con la plantilla del Anexo F; el kit ya trae `docs/DECISIONES.md` con ADR-001 a ADR-003.
- **Opciones:** (1) Solo `docs/adr/`. A favor: un único lugar. En contra: los agentes del kit escriben en `DECISIONES.md`. (2) Borrador en `DECISIONES.md` + transcripción a `docs/adr/` con la misma numeración. A favor: se decide en el momento sin cambiar el flujo del kit. En contra: copia manual en T-09. (3) Dos registros independientes. En contra: numeraciones que divergen.
- **Decisión:** opción 2. El entregable es `docs/adr/`; `DECISIONES.md` termina como índice con enlaces.
- **Qué acepto a cambio:** 5 minutos de transcripción en T-09 y el riesgo de olvidar una (se revisa con el checklist).
- **Evidencia:** `docs/adr/`, T-09 de `docs/PLAN.md`.

## ADR-005: Pagadoras y parámetros del producto en `application.yml`, no en tablas
Estado: aceptada · Etiquetas: datos · alcance (supuesto S-01)
- **Problema:** CRED-201 pide "dos entidades: asociado y solicitud" y "el Anexo A como configuración (no como tablas)". La semilla del Anexo B trae pagadoras.
- **Opciones:** (1) Tabla `pagadora`. A favor: integridad referencial. En contra: tercera entidad, prohibida. (2) `application.yml` (`libranza.pagadoras`) leído con `@ConfigurationProperties` detrás de `PagadoraCatalogoPort`. A favor: respeta el enunciado y es fácil de cambiar por otra fuente después. En contra: cambiar un convenio exige reiniciar. (3) JSON en el classpath. En contra: otro formato y otro lector.
- **Decisión:** opción 2. Los datos de referencia que cambian poco van junto a los parámetros del Anexo A, y el dominio no sabe de dónde vienen.
- **Qué acepto a cambio:** sin FK `solicitud.pagadora_id → pagadora`; un cambio de convenio requiere despliegue o reinicio.
- **Evidencia:** `application.yml`, `PagadoraConfiguracionAdapter`, pruebas de `SimuladorLibranza`.

## ADR-006: JWT HS256 firmado y validado localmente, sin endpoint de login; token desde una tarea Gradle
Estado: aceptada (reemplaza para este reto el `POST /auth/login` + tabla `usuario` por defecto del kit) · Etiquetas: seguridad
- **Problema:** el Anexo C exige un Bearer "firmado localmente" con `sub`, `agencia` y `rol`; están fuera de alcance los "endpoints o entidades adicionales" y el "proveedor de identidad real".
- **Opciones:** (1) `POST /auth/login` + tabla `usuario` (opción del kit). En contra: un endpoint y una entidad adicionales. (2) Resource Server con HS256 y secreto `JWT_SECRET`, más una herramienta de línea de comandos (`generarToken`) en `src/test`. A favor: cumple el contrato sin agregar superficie. En contra: secreto simétrico compartido entre emisor y API. (3) RS256 con par de llaves. A favor: el API solo tiene la llave pública. En contra: más configuración para un emisor que es local de todas formas.
- **Decisión:** opción 2: `NimbusReactiveJwtDecoder.withSecretKey`, validador que exige la claim `agencia`, `rol` → `ROLE_ANALISTA`, 401 sin token o con token inválido, 403 con otro rol.
- **Qué acepto a cambio:** quien tenga el secreto puede emitir tokens (riesgo R14); en producción iría un IdP con RS256.
- **Evidencia:** `SeguridadConfig`, `JwtConfig`, `GenerarToken`, pruebas de T-05, curl del README.

## ADR-007: El aislamiento por agencia se aplica en la consulta y se vuelve a verificar en el dominio; 404 idéntico
Estado: aceptada · Etiquetas: seguridad · datos
- **Problema:** regla 7 + RNF de aislamiento + el incidente del 1 de diciembre (la autorización solo se aplicaba en el camino sin caché).
- **Opciones:** (1) Buscar por id y comparar la agencia en el controller. En contra: si algo se pone delante (una caché), se salta el control. (2) `WHERE id = ? AND agencia = ?` en el adaptador + `Solicitud.esVisiblePara(analista)` en el caso de uso. A favor: la fila ajena nunca sale de la BD, hay defensa en profundidad y la regla queda en el dominio. En contra: dos puntos que mantener. (3) 403 para las ajenas. En contra: revela que el id existe; el enunciado pide 404.
- **Decisión:** opción 2. Id inexistente, ajeno o mal formado responden el mismo 404 y el mismo cuerpo.
- **Qué acepto a cambio:** los ids son secuenciales y adivinables (R8); la protección real es el filtro por agencia, no ocultar el id.
- **Evidencia:** `SolicitudR2dbcRepository.findByIdAndAgencia`, `ConsultarSolicitudUseCase`, prueba del Gherkin 4.

## ADR-008: Sin caché ni Redis en la consulta (decisión de no hacer)
Estado: aceptada · Etiquetas: rendimiento · seguridad · alcance
- **Problema:** el GET debe cumplir p95 < 150 ms y los datos personales no pueden quedar en cachés. La caché del 1 de diciembre causó la fuga y llevó el heap al 93 %.
- **Opciones:** (1) Caché en memoria. En contra: crece con el tráfico y guarda datos personales. (2) Redis con llave `(agencia, id)` y TTL. A favor: compartida entre instancias y acotada. En contra: datos personales en la caché (choca con el RNF), un componente más y la invalidación del estado. (3) Sin caché: lectura por PK + agencia y asociado por PK. A favor: simple, cumple el RNF de datos y el estado siempre está al día. En contra: cada GET va a la BD.
- **Decisión:** opción 3. Una lectura por PK en MySQL local está muy por debajo de 150 ms; si la medición lo contradice, se aplica la ruta segura del POSTMORTEM (llave con agencia, sin datos personales, tamaño máximo, TTL corto).
- **Qué acepto a cambio:** más carga sobre la BD en el pico; depende de que el índice PK se use (por diseño).
- **Evidencia:** `SolicitudPersistenceAdapter`, k6 del GET (si sobra tiempo), `POSTMORTEM.md`.

## ADR-009: Aritmética en `BigDecimal`, redondeo `HALF_UP` a peso entero por componente y compromiso comparado de forma exacta
Estado: aceptada · Etiquetas: datos (supuestos S-04, S-05, S-06, S-15)
- **Problema:** regla 4 ("todo en pesos enteros") y regla 5; el ejemplo del Anexo C fija los resultados esperados.
- **Opciones:** (1) `double` y `Math.round`. En contra: errores binarios con dinero y prohibido por los estándares. (2) `BigDecimal` con `DECIMAL128`, cada componente a `setScale(0, HALF_UP)`; compromiso comparado en enteros (`descuentos + cuota_total > salario × límite`) y mostrado con `setScale(4, HALF_UP)`. (3) Truncar (`DOWN`). En contra: no hay base para elegirlo y favorece de forma sistemática a una parte.
- **Decisión:** opción 2. Reproduce el ejemplo: 717.042,37 → 717.042; 7.000; 724.042; 26.065.512; 0,398581 → 0,3986.
- **Qué acepto a cambio:** si la cooperativa redondea distinto (por ejemplo, el total y no cada componente), puede haber 1 peso de diferencia; queda registrado como supuesto.
- **Evidencia:** `CuotaFrancesa`, `Compromiso`, prueba del ejemplo del Anexo C.

## ADR-010: Identificadores `SOL-AA-NNNNNN` y `ASO-NNNN` con consecutivos `AUTO_INCREMENT` en MySQL
Estado: aceptada · Etiquetas: datos (supuestos S-08, S-09)
- **Problema:** el contrato y la semilla usan ids con formato de negocio; hay 4 instancias radicando a la vez.
- **Opciones:** (1) UUID. En contra: rompe el formato del contrato. (2) `MAX(id) + 1`. En contra: carrera entre instancias y duplicados. (3) Tablas `consecutivo_solicitud` (AUTO_INCREMENT = 3990) y `consecutivo_asociado` (AUTO_INCREMENT = 6): se inserta una fila y se lee el número generado; el dominio le da formato. A favor: atómico sin locks de aplicación. En contra: dos tablas técnicas y huecos si hay rollback.
- **Decisión:** opción 3. MySQL no tiene secuencias; `AUTO_INCREMENT` es la secuencia atómica disponible. El año es el de radicación en Bogotá y el consecutivo no se reinicia por año.
- **Qué acepto a cambio:** huecos en la numeración; ids enumerables (mitigado con ADR-007); 7 dígitos si se pasa de 999.999.
- **Evidencia:** `V1__crear_tablas.sql`, `ConsecutivoAdapter`, pruebas de `SolicitudId`/`AsociadoId`.

## ADR-011: La solicitud guarda una foto de la oferta; el estado `VIGENTE`/`VENCIDA` se calcula en cada lectura con el reloj de Bogotá
Estado: aceptada · Etiquetas: datos (supuestos S-07, S-14)
- **Problema:** regla 6 (vence a los 10 días; `VENCIDA` pasado el plazo) y la regla 8, que cambia los datos del asociado; el incidente de las 10:31 mostró un estado congelado.
- **Opciones:** (1) Recalcular la oferta al consultar. En contra: cambia si cambian la configuración o el salario. (2) Guardar la oferta y el estado. En contra: el estado queda viejo (como a las 10:31) o exige un job. (3) Guardar la oferta y `vence`, y derivar el estado al leer con un `Clock` inyectado.
- **Decisión:** opción 3. `vence` = fecha de radicación en Bogotá + 10; `VENCIDA` si hoy (Bogotá) > `vence`.
- **Qué acepto a cambio:** la consulta muestra los datos **actuales** del asociado junto a una oferta calculada con los de entonces.
- **Evidencia:** `Solicitud.estadoAl`, tabla `solicitud`, pruebas de los bordes del 21 y el 22.

## ADR-012: Supuestos tomados ante ambigüedades del enunciado
Estado: aceptada · Etiquetas: alcance
- **Problema:** "No se responden preguntas. Decide, registra el supuesto en un ADR y continúa."
- **Opciones:** (1) Detenerse a preguntar. No es posible. (2) Tomar el supuesto más literal y coherente con los ejemplos, y registrarlo. (3) Implementar varias variantes configurables. En contra: complejidad sin requisito.
- **Decisión:** opción 2. Supuestos S-01 a S-20 de `docs/ANALISIS.md` §7. Los clave: pagadora desconocida → `PAGADORA_SIN_CONVENIO`; identidad del asociado = tipo + documento; se actualizan los datos laborales **y el contacto** (lo exige el ejemplo de la consulta); el id mal formado da 404; el correo no se enmascara.
- **Qué acepto a cambio:** el evaluador puede interpretar distinto algún punto; cada supuesto está aislado en un método del dominio y es fácil de cambiar.
- **Evidencia:** `docs/ANALISIS.md` §7 y las pruebas que fijan cada supuesto.

## ADR-013: Lo que se decide no hacer
Estado: aceptada · Etiquetas: alcance
- **Problema:** 120 minutos de reloj, con la prioridad CRED-201 → CRED-203 → CRED-202.
- **Opciones:** (1) Hacer todo a medias. (2) Cerrar CRED-201 y CRED-203 con pruebas y recortar desde el final.
- **Decisión:** opción 2. **No se hace:** CRED-202 — decisión de Santiago (2026-12-14): **solo back-end**; la propuesta de pantalla queda descrita en PLAN T-10 (HTML + JS servido por Spring, datos solo en memoria, «Nueva atención» y 5 min de inactividad limpian todo, axe-cli); el seguro de desempleo (solo la guía); caché y Redis (ADR-008); login e IdP (ADR-006); pruebas de integración con MySQL y de la cadena de seguridad completa (ADR-001, R5); listados y paginación; RabbitMQ.
- **Qué acepto a cambio:** sin pantalla no hay evidencia de WCAG ni de LCP (ADR-014).
- **Evidencia:** `BITACORA.md` (lo que faltó y cómo lo haría).

## ADR-014: Verificación: qué se probó, qué no y por qué
Estado: aceptada (los resultados se completan en T-09) · Etiquetas: pruebas
- **Problema:** "Verificación mínima: pruebas automatizadas con un solo comando, una medición de rendimiento del endpoint más exigido y una revisión automática de accesibilidad".
- **Opciones:** (1) Unitarias por capa (ADR-001) + medición del POST a 8 rps con un script Node.js sin dependencias + curl manual de 401/403/404. (2) Agregar Testcontainers y `@SpringBootTest`. En contra: tiempo y dependencia de Docker en las pruebas. (3) k6 en Docker. En contra: no hay acceso a la imagen `grafana/k6` en el equipo (dicho por Santiago). (4) JMeter o Gatling. En contra: no están instalados y son pesados de preparar.
- **Decisión:** opción 1. Comando único: `cd prueba; .\gradlew.bat test`. Rendimiento: `node carga/radicar-8rps.mjs`, tasa de llegada constante de 8/s durante 60 s (480 POST), reporta p50/p95/p99 y falla si p95 ≥ 300 ms. **Accesibilidad: no probada**, porque CRED-202 se recortó (ADR-013); no hay pantalla que revisar.
- **Qué acepto a cambio:** no se prueban en automático el SQL real, las migraciones ni la cadena de seguridad (se verifican a mano con `bootRun` + curl); la medición es en un portátil con MySQL local, no en producción.
- **Evidencia:** salida de `gradlew test`, `docs/evidencia/rendimiento-post.txt`, `docs/EVIDENCIA-PRUEBAS.md`.

## ADR-015: Seguros como Strategy (`ReglaSeguro`) para extender sin tocar el cálculo
Estado: aceptada · Etiquetas: arquitectura
- **Problema:** regla 3 (seguro de vida obligatorio) y el Anexo E (seguro de desempleo opcional con su propia condición) que CRED-203 pide dejar listo para extender.
- **Opciones:** (1) Calcular el seguro de vida directamente en `SimuladorLibranza`. En contra: agregar el desempleo obliga a meter un `if` con contrato y elección en el cálculo. (2) Interfaz `ReglaSeguro` con una implementación por seguro, inyectadas como lista. A favor: Open/Closed, la complejidad se mantiene ≤ 6 y la guía para el junior es mecánica.
- **Decisión:** opción 2.
- **Qué acepto a cambio:** una interfaz y una clase más para un solo seguro hoy.
- **Evidencia:** `ReglaSeguro`, `SeguroVidaDeudor`, `COMO-EXTENDER.md`.

## ADR-016: Contrato JSON en snake_case por DTO y rangos del Anexo A validados en el dominio
Estado: aceptada · Etiquetas: arquitectura
- **Problema:** el Anexo C usa snake_case (`plazo_meses`, `cuota_total`) y los rangos de monto y plazo están en la configuración (Anexo A).
- **Opciones:** (1) `spring.jackson.property-naming-strategy` global. En contra: no aplica en `WebTestClient.bindToController`, así que las pruebas no verían el contrato real. (2) `@JsonNaming(SnakeCaseStrategy)` en cada record DTO. (3) Rangos con `@Min`/`@Max` fijos. En contra: duplican la configuración. (4) Rangos en `ParametrosLibranza.validarMontoYPlazo` → `DatoInvalidoException` → 400 con el campo.
- **Decisión:** opciones 2 y 4. Bean Validation cubre la forma (obligatorio, patrón, positivo) y el dominio, los límites de negocio configurables.
- **Qué acepto a cambio:** una anotación por DTO y dos fuentes de 400 (las une el `GlobalExceptionHandler` con el mismo formato `{campo, motivo}`).
- **Evidencia:** DTOs en `dto/in`/`dto/out`, pruebas de controller y de `ParametrosLibranza`.

---

## Problemas encontrados
| Síntoma | Causa raíz | Solución | Prueba que lo cubre |
|---|---|---|---|
| | | | |
