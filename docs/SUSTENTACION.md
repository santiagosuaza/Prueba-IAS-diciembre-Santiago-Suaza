# Sustentación: radicación de libranza (30 min, sin IA)

Formato: unos 10 min de presentación, preguntas, y **un cambio en vivo**. Regla: lo que no se pueda explicar no cuenta. Todo lo de aquí sale del código entregado. Las rutas del código son relativas a `prueba/src/main/java/com/ias/prueba/`.

---

## 1. Guion de 10 minutos

### Negocio (2 min)
- **Trébol Andino** tiene 54 agencias y 310 analistas que radican unas 2.600 libranzas al día. El pico, los primeros 5 días hábiles del mes entre 8 y 10 a. m., llega a **8 radicaciones por segundo**.
- **Libranza:** la cuota se descuenta de la nómina. Solo se presta si la **pagadora tiene convenio** vigente.
- **Tres reglas que mandan:**
  - La cuota total no puede llevar el **compromiso por encima del 50 %** del salario neto; por encima del 40 % se radica con advertencia.
  - Con **menos de 12 meses** en la pagadora se usa la tasa del segmento siguiente, y un segmento C que deba subir no se financia.
  - La preaprobación **vence a los 10 días**.
- **Contexto del incidente:** el 1 de diciembre un analista vio la solicitud de otra agencia. Por eso el aislamiento por agencia es **el requisito más importante** de mi solución, no un detalle.
- **Qué entregué:**
  - **CRED-201:** API y persistencia, con 143 pruebas (incluye el login).
  - **Después de la entrega:** `POST /auth/login` (ADR-018), paquetes por agregado (ADR-017) y secreto JWT por defecto para desarrollo (ADR-006).
  - **CRED-203:** postmortem, matriz de riesgos y guía de extensión.
  - **CRED-202 (pantalla):** la recorté de forma consciente, porque la prioridad del enunciado es 201 → 203 → 202 (ADR-013).

### Arquitectura y modelo (3 min)
- **Hexagonal** en tres capas:
  - `domain`: reglas puras, sin Spring.
  - `application`: dos casos de uso que orquestan y definen la transacción.
  - `infrastructure`: `entrypoints/web` (REST), `drivenadapters` (R2DBC y configuración), seguridad y configuración.
- **Paquetes por agregado (ADR-017):** dentro de cada capa, una carpeta por concepto con el mismo nombre (`solicitud`, `asociado`, `pagadora`, `libranza`, `seguro`, `analista`). Los puertos viven junto a su agregado en `gateways/`. Para seguir «solicitud» se abre esa carpeta en cada nivel.
- **El dominio no conoce frameworks.** La única excepción son los puertos, que devuelven `Mono` de Reactor (ADR-003).
- **Modelo:**
  - **`SimuladorLibranza`** orquesta el cálculo en este orden: rangos → convenio → segmento → cuota francesa → seguros → compromiso → advertencias.
  - Cada regla vive en su objeto: `Pagadora.exigirConvenioVigente`, `Segmento.siguiente()`, `CuotaFrancesa.calcular`, `Compromiso.supera`.
  - **`Solicitud`** es inmutable, guarda la foto de la oferta y sabe su `estadoAl(hoy)` y si `esVisiblePara(analista)`.
- **Datos:**
  - Solo **dos tablas de negocio**, `asociado` y `solicitud`, como pide el enunciado.
  - Las **pagadoras y los parámetros** del Anexo A están en `application.yml` y no en tablas (ADR-005).
  - Dos tablas técnicas de consecutivos generan los ids `SOL-26-NNNNNN` y `ASO-NNNN` (ADR-010).
- **Stack:** Java 21, Spring Boot 4, WebFlux, R2DBC y MySQL 8.4, con Flyway por JDBC solo al arrancar.

### Demo (3 min)
Antes de la sesión: `docker compose up -d` y la app corriendo (IntelliJ o `bootRun`; arranca sin configurar `JWT_SECRET` gracias al valor de desarrollo). En Postman, una petición de login por usuario: `a.mejia` (AG-12) y `p.vargas` (AG-07), clave `demo1234`.

0. **`POST /auth/login`** con `a.mejia` → `200` con `access_token`. Usarlo como Bearer en lo siguiente. Clave mala → `401` «Usuario o clave incorrectos», igual que con un usuario inexistente.

1. **POST con el ejemplo del Anexo C** → `201`, `cuota_total` 724.042 y `compromiso` 0,3986, sin advertencias. Mostrar el header `Location`.
2. **GET de SOL-26-003989 con el token de AG-12** → `200`, documento `XXXXXX6789`, celular `XXXXXX2210`, estado **VENCIDA**. Vencía el 11 de diciembre: el estado se calcula al leer.
3. **El mismo GET con el token de `p.vargas` (AG-07)** → `404`. Después, `GET /solicitudes/abc` → **mismo cuerpo**. «Para él, no existe».
4. **ASO-0003 por 20 millones** → `422 CAPACIDAD_INSUFICIENTE`. «Y no se guardó nada: el cálculo va antes de cualquier escritura».
5. **Sin token** → `401`.

### Pruebas, seguridad y riesgos (2 min)
- **Pruebas:** 143 unitarias por capa (48 del login), que cubren los 4 escenarios Gherkin y los bordes (11 meses y 29 días; 12 meses exactos; 50 % exacto; 50 % + 1 peso; 40 % exacto). Corren con un comando y sin Docker.
- **Rendimiento:** con un script Node a unas 8 peticiones por segundo, el POST dio p95 de **50,1 ms** (meta 300) y el GET **20,0 ms** (meta 150). No hizo falta caché.
- **Seguridad:**
  - JWT HS256 que exige la claim `agencia`.
  - La agencia sale **del token** y va en el `WHERE`.
  - Los logs no llevan documento, nombre ni celular.
  - El 500 no expone el stacktrace.
- **Mayor riesgo:** el secreto HS256 compartido (R14), agravado porque en desarrollo tiene un valor por defecto conocido: si alguien despliega sin `JWT_SECRET`, cualquiera con el repo fabrica tokens. Y el login no tiene bloqueo por intentos (R18). Lo resuelve un IdP con RS256.

---

## 2. Mapa de decisiones

| # | Decisión | Por qué, en una frase | Alternativa descartada |
|---|---|---|---|
| 001 | Pruebas unitarias por capa | Rápidas y sin Docker, y aun así verifican JSON, 400 y `ProblemDetail` con `bindToController` | `@SpringBootTest` + Testcontainers: más lento de escribir en 120 min |
| 003 | WebFlux + R2DBC + MySQL | Pocos hilos atienden el pico, y el proyecto base del equipo ya era reactivo | MVC + JPA: un hilo por petición y "magia" de JPA que no hace falta |
| 005 | Pagadoras en `application.yml` | El enunciado prohíbe una tercera entidad y pide el Anexo A como configuración | Tabla `pagadora` |
| 006 | JWT HS256 local, secreto con valor por defecto solo de desarrollo | El contrato pide token "emitido localmente"; el valor por defecto deja arrancar desde el IDE sin configurar nada | Sin valor por defecto (la app no arranca desde IntelliJ sin configurar la variable) |
| 007 | Agencia en el `WHERE` + verificación en el dominio + 404 idéntico | La fila ajena nunca sale de la BD; aunque alguien ponga algo delante, el dominio la vuelve a filtrar | Comparar en el controller: es justo lo que la caché saltó el 1 de diciembre |
| 008 | Sin caché | La medición dio p95 de 20 ms, y una caché arriesga datos personales y estados viejos | Redis con llave `(agencia, id)` |
| 009 | `BigDecimal`, `HALF_UP` por componente, límite comparado exacto | Reproduce el Anexo C al peso, y el 50 % exacto no se redondea a favor de nadie | `double`, o comparar el valor redondeado a 4 decimales |
| 010 | Consecutivos con `AUTO_INCREMENT` | MySQL no tiene secuencias, y `MAX+1` duplica ids entre instancias | UUID (rompe el formato) o `MAX(id)+1` |
| 011 | Foto de la oferta + estado calculado al leer | La oferta es lo que se entregó al asociado, y el estado no puede quedar congelado (10:31 del incidente) | Guardar el estado o recalcular la oferta |
| 012 | Supuestos registrados | "No se responden preguntas: decide y registra" | Detenerse |
| 013 | Recortar CRED-202 | Prioridad explícita del enunciado | Tres tickets a medias |
| 015 | Seguros como Strategy (`ReglaSeguro`) | El Anexo E anuncia otro seguro: se agrega con una clase nueva, sin tocar el simulador | Un `if` en el cálculo |
| 016 | `@JsonNaming` por DTO; rangos en el dominio | La estrategia global no aplica en `bindToController`, y los rangos ya están en la configuración | `@Min`/`@Max` fijos que duplican el Anexo A |
| 017 | Paquetes por agregado en cada capa; puertos en `gateways/` | El mismo nombre en cada capa ubica todo lo de un concepto; los puertos quedan junto al modelo que sirven | Paquetes por tipo (`model/`, `port/`, `persistence/`) con 26 clases en uno |
| 018 | `POST /auth/login` con usuarios de demo en `application.yml` (BCrypt) | Se pidió un login como en Postman; en configuración y no en tabla, porque el enunciado limita a dos entidades | Solo `generarToken` (sigue como alternativa) o tabla `usuario` |

---

## 3. Preguntas probables con respuesta

### 3.1 Diseño (18 %)

**¿Por qué hexagonal y no capas simples?**
Porque las reglas de la libranza son el corazón del negocio y deben poder probarse y cambiarse sin la BD ni HTTP. `SimuladorLibranza` y `Solicitud` se prueban con `new`, sin Spring. Si mañana las pagadoras salen de un servicio en vez del YAML, solo cambia `PagadoraConfiguracionAdapter`, porque el dominio solo conoce `PagadoraCatalogoPort`.

**¿Qué principio SOLID aplicaste y dónde?**
- **Open/Closed** en `ReglaSeguro`: el seguro de desempleo es una clase nueva más un `@Bean`; `SimuladorLibranza` recibe `List<ReglaSeguro>` y no cambia.
- **Inversión de dependencias:** los casos de uso dependen de puertos (`SolicitudRepositoryPort`, `ConsecutivoPort`), no de R2DBC.
- **Responsabilidad única:**
  - un caso de uso por operación (`RadicarSolicitudUseCase`, `ConsultarSolicitudUseCase`);
  - mappers aparte;
  - el controller solo traduce.

**¿Qué complejidad tiene el cálculo?**
Es constante por solicitud: `(1+i)^n` con `BigDecimal.pow(n)` y n ≤ 72, más una división. No hay bucles sobre datos. Cada radicación hace pocas sentencias por clave: búsqueda del asociado por índice único, uno o dos INSERT de consecutivo, INSERT o UPDATE del asociado e INSERT de la solicitud.

**¿Cómo escalaría?**
La API no tiene estado: el token lleva la identidad y no hay sesión ni caché local. Se agregan instancias detrás de un balanceador. Los consecutivos ya son seguros entre instancias porque `AUTO_INCREMENT` es atómico. El cuello sería MySQL: pool R2DBC dimensionado, réplica de lectura para el GET (con cuidado del atraso, como en el incidente) y particionar `solicitud` por año (~950.000 filas al año).

**¿Por qué el orden rangos → convenio → segmento → capacidad?**
Del rechazo más barato y explicable al más costoso. Un monto fuera de rango ni siquiera merece mirar la pagadora. Está en `SimuladorLibranza.simular`. Hay un borde conocido: si la pagadora **no está en el catálogo**, el caso de uso responde `PAGADORA_SIN_CONVENIO` antes de que el simulador valide el monto.

### 3.2 Diagnóstico (18 %)

**¿Qué problema tuviste y cómo encontraste la causa?** Cuatro casos reales:

1. **`total_apagar` en la respuesta.**
   - Síntoma: el primer POST real devolvía ese nombre.
   - Hipótesis: la estrategia de nombres.
   - Evidencia: `SnakeCaseStrategy` parte `totalAPagar` en `total` + `a` + `pagar` y une la "A" suelta con lo que sigue.
   - Solución: `@JsonProperty("total_a_pagar")`. La prueba del controller fija el nombre exacto.
2. **Un 500 donde debía haber un 401.**
   - Síntoma: sin JWT en el contexto, `AnalistaAutenticado` lanza `AuthenticationCredentialsNotFoundException`, y esa excepción caía en el handler genérico `Exception` → 500.
   - Solución: un handler de `AuthenticationException` → 401, con su prueba.
3. **Una prueba roja en `JwtConfigTest`.**
   - Síntoma: esperaba solo `ROLE_ANALISTA`.
   - Evidencia: Spring Security 7 agrega la autoridad `FACTOR_BEARER`.
   - Causa: no era un defecto del código sino un supuesto de la prueba. La prueba ahora compara solo las autoridades `ROLE_`.
4. **El postmortem del 1 de diciembre** es el diagnóstico grande. Hipótesis descartadas con evidencia por hora:
   - El front: los reportes cesan a las 11:03, antes del rollback de las 11:25.
   - La réplica: se puso al día a las 08:09 y la fuga siguió.
   - Subir a 8 instancias: serían 8 cachés sin límite.
   - La prueba definitiva es el log de las 09:14:20: `agencia=AG-07 ... 200 cache=HIT t=3ms`.

**¿En qué capa estaba la causa del incidente y por qué no en otra?**
En la **capa de aplicación del back-end**: la caché estaba **delante** de la autorización y con llave solo `id`. La contraprueba es el log de las 09:41:07: con MISS, la misma analista de AG-07 recibió 404. La autorización funcionaba, pero la caché la saltaba.

### 3.3 Pruebas (15 %)

**¿Qué no está probado y por qué?**
- Sin prueba automática: el SQL real contra MySQL, Flyway, la cadena real `SecurityWebFilterChain` (401/403), el rollback de `@Transactional`, la concurrencia de consecutivos y el `toString()` enmascarado. Todo eso se verificó con curl y con la carga.
- La accesibilidad no se probó porque no hay pantalla.
- El porqué está en el ADR-014: en 120 minutos prioricé reglas y aislamiento, y lo registré como riesgo R5.

**¿Cómo probaste la concurrencia?**
Con carga real: 480 POST lanzados a ritmo constante, sin esperar la respuesta anterior, y cada uno dando de alta un asociado nuevo. Hubo 0 respuestas 409 y 0 errores 5xx, todas 201. Eso ejercita los consecutivos y las transacciones en paralelo. No probé dos agencias dando de alta **el mismo documento** a la vez: el índice único `uk_asociado_documento` hace que la segunda falle con `DuplicateKeyException` → 409 (R1). La prueba sería disparar dos POST simultáneos con el mismo documento y esperar un 201 y un 409.

**¿Cómo pruebas el aislamiento si el adaptador fallara?**
`ConsultarSolicitudUseCaseTest` simula un puerto **defectuoso** que devuelve una solicitud de AG-12 a un analista de AG-07, y verifica que el filtro `esVisiblePara` del dominio la descarta → `NoEncontradoException`. Es defensa en profundidad probada.

**¿Por qué tus pruebas no se quedan en `assertNotNull`?**
Porque eso quedó prohibido en los criterios. Las pruebas verifican valores exactos (724.042), `verify(never())` sobre las escrituras en el 422 y el cuerpo JSON exacto del 404.

### 3.4 Mantenibilidad (10 %)

**¿Cómo agrego una regla o variante nueva sin tocar lo existente?**
Con el seguro de desempleo como ejemplo (`COMO-EXTENDER.md`):
1. `SeguroDesempleo implements ReglaSeguro`.
2. Su `@Bean` en `LibranzaConfig`.
3. El parámetro `1.20` en `application.yml`.
4. El campo opcional en el DTO.
5. La migración `V3`.

El simulador no se toca, y el compromiso lo incluye solo porque suma todos los seguros. Un parámetro de negocio (tasas, límites, vigencia) se cambia en el YAML, sin código.

**¿Cómo cambio la vigencia de 10 a 15 días?**
`application.yml` → `libranza.vigencia_preaprobacion_dias: 15`. `Solicitud.radicar` recibe `parametros.vigenciaDias()`. Las solicitudes ya radicadas conservan su `vence`, porque es parte de la foto.

### 3.5 Seguridad (10 %)

**¿Qué vulnerabilidades consideraste?**
- **Login (ADR-018):** claves en BCrypt, no en texto plano; el 401 es idéntico y tarda lo mismo si el usuario no existe (compara contra un hash ficticio), así no se pueden adivinar usuarios; BCrypt corre en `boundedElastic` para no bloquear el event loop; la clave no llega a logs (`toString` enmascarado). Falta: bloqueo por intentos y rate limit (R18).
- **BOLA / IDOR**, la del incidente: agencia del token en el `WHERE`, verificación en el dominio y 404 idéntico (ajeno, inexistente y mal formado dan el mismo cuerpo, sin pistas).
- **Autenticación rota:** JWT con firma, expiración y claim `agencia` obligatoria; secreto de al menos 32 bytes o la app no arranca.
- **Exposición de datos:** documento y celular enmascarados en la respuesta, logs solo con id, agencia y analista, y `toString()` enmascarado.
- **Errores:** `ProblemDetail` sin stacktrace; el 500 dice "Error interno".
- **Secretos:** `JWT_SECRET` por variable de entorno; en local hay un valor por defecto conocido solo para desarrollo (ADR-006, R14). `.env` en `.gitignore`.

**¿Qué pasa si envío datos maliciosos?**
- Bean Validation en `AsociadoRequest` rechaza con 400 y la lista `{campo, motivo}`: patrones (`CC|CE|PA`, celular de 10 dígitos, `PAG-\d{2}`), `@Email` y `@Positive`.
- Los campos desconocidos se ignoran (`ignoreUnknown`), así que no hay asignación masiva.
- SQL injection: no hay SQL armado con texto. R2DBC usa consultas derivadas con parámetros, y los consecutivos son SQL fijo.
- JSON malformado → 400 `cuerpo`.
- Un token con `"agencia":"AG-12"` **firmado por mí** no sirve sin el secreto: firma inválida → 401.

**¿Por qué el login si el enunciado dice que no hay endpoints extra?**
Fue una desviación consciente, registrada en ADR-018: el token sigue siendo "firmado y emitido localmente", solo que lo emite la API. Los usuarios van en configuración y no en una tabla para no agregar una tercera entidad. La tarea `generarToken` sigue existiendo.

**¿Y si alguien cambia la agencia en el body?**
No hay campo de agencia en el body. La agencia **solo** sale del token, en `AnalistaAutenticado.obtener()`.

### 3.6 Integración y datos (8 %)

**¿Por qué esos índices?**
- `pk_solicitud (id)`: el GET busca por id. La agencia se filtra sobre esa única fila, así que no hace falta un índice compuesto.
- `uk_asociado_documento (tipo_documento, documento)`: identidad del asociado; búsqueda en cada radicación; y evita duplicados ante carreras.
- `ix_solicitud_asociado`: soporta la FK y futuras consultas por asociado.

**¿Qué pasa si dos analistas radican al mismo asociado al tiempo?**
- **Si el asociado ya existe**, ambas radicaciones lo actualizan y gana la última (*last write wins*, R11). Cada solicitud guarda **su propia foto** de la oferta, así que ninguna queda inconsistente.
- **Si el asociado es nuevo**, la segunda choca con el índice único → `DuplicateKeyException` → **409** "reintente".
- Con más tiempo: `@Version` en `asociado` y un reintento acotado.

**¿Por qué no hay bloqueos explícitos?**
Ningún recurso se agota (no hay saldo ni cupo compartido): cada radicación crea su fila. Los ids salen de `AUTO_INCREMENT`, que es atómico sin locks de aplicación. La transacción usa el aislamiento por defecto de InnoDB (REPEATABLE READ).

**¿Qué hace la transacción si el 422 sale en medio?**
El 422 sale **antes** de cualquier escritura: `calcularOferta` va primero en `RadicarSolicitudUseCase.ejecutar`. Si algo falla después (por ejemplo, el INSERT de la solicitud), `@Transactional` revierte el asociado. Los consecutivos dejan un hueco, y eso se acepta (ADR-010).

### 3.7 Cambios y documentación (8 %)

**¿Cómo ejecuta y evoluciona esto otro desarrollador?**
- El **README** explica cómo probar en un comando, instalar, obtener el token, usar curl y medir.
- Los **ADR** dan el porqué de cada decisión, con la alternativa descartada.
- **`COMO-EXTENDER.md`** es la receta paso a paso, con un ejemplo numérico y los errores típicos.
- Los **commits** son pequeños, en Conventional Commits y en español.
- **Flyway** versiona el esquema (nunca se edita V1 o V2, se crea V3).

### 3.8 Riesgo técnico (7 %)

**¿Cuál es el mayor riesgo en producción?**
- **R14/R2:** el secreto HS256 compartido. Quien lo tenga emite tokens de **cualquier agencia** y se salta el aislamiento. Mitigación: IdP con RS256, donde la API solo tiene la llave pública.
- **R3:** que alguien reintroduzca una caché "para cumplir los 150 ms". La mitigación es la ruta segura de `POSTMORTEM.md` §7 y la prueba de acceso cruzado como compuerta del pipeline.

### 3.9 Coordinación (6 %)

**¿Cómo lo dividirías para un equipo?**

| Persona | Qué hace |
|---|---|
| 1 | Dominio (simulador y reglas), contra el ejemplo del Anexo C |
| 2 | Persistencia y migraciones |
| 3 | REST y seguridad |
| 4 | Pantalla CRED-202 contra un mock del contrato |

Los puertos y el contrato del Anexo C son la frontera entre equipos, así que pueden trabajar en paralelo. Uno se encarga de la medición de carga y de la prueba de aislamiento en CI.

**¿Qué le enseñarías a un junior?**
1. Las reglas van en el dominio, no en el controller.
2. Dinero en `BigDecimal` con redondeo explícito.
3. Nunca `.block()` en reactivo; los errores se emiten con `Mono.error`.
4. La autorización va en la consulta, no "después".
5. Nunca loguear datos personales.

Con la guía de extensión practica todo esto en una tarea real.

---

## 4. Cambios en vivo probables y dónde tocar

| Te piden | Dónde | Prueba a ajustar o agregar |
|---|---|---|
| Cambiar el límite legal, el umbral, una tasa o la vigencia | `application.yml` (`libranza.*`) | Las de `SimuladorLibranzaTest` que dependen del valor (vía `DatosPrueba`) |
| Agregar el seguro de desempleo | Seguir `COMO-EXTENDER.md` | `SeguroDesempleoTest` (24.000, FIJO → 422) |
| Que 12 meses exactos también suba de segmento | `Pagadora.segmentoAplicable`: `<` pasa a `<=` | El caso parametrizado de 12 meses |
| Que el 50 % exacto también se rechace | `Compromiso.supera`: `> 0` pasa a `>= 0` (con cuidado: lo usa también la alerta del 40 %) | Bordes de `CompromisoTest` |
| Un código de rechazo nuevo | `CodigoRechazo` + lanzar `ReglaNegocioException` donde aplique; el handler ya lo convierte en 422 | Prueba de dominio y del controller |
| Enmascarar el correo | `Contacto` (un método como `celularEnmascarado`) + `ConsultaSolicitudRestMapper` | `ConsultaSolicitudRestMapperTest` |
| Agregar el campo X a la respuesta | DTO en `dto/out` + mapper (snake_case automático; ojo con nombres como `totalAPagar`) | Prueba del controller |

Método en vivo: primero la prueba roja, luego el cambio mínimo, luego `.\gradlew.bat test`.

---

## 5. Qué haría con más tiempo (en orden)

1. **CRED-202**, la pantalla, con datos solo en memoria, limpieza a los 5 minutos y revisión con axe (diseño en ADR-013).
2. **Bloqueo por intentos y rate limit en el login** (R18).
3. **Prueba automática de la cadena 401/403** (`WebTestClient` + `mockJwt()`) y de los `toString()` enmascarados.
4. **Integración contra MySQL** (`app_test`): SQL, Flyway, rollback y dos POST simultáneos con el mismo documento (esperado: 201 + 409).
5. **IdP con RS256**, para quitar el secreto compartido.
6. **401/403 con cuerpo `ProblemDetail`** (`ServerAuthenticationEntryPoint`).
7. **Medición en preproducción** con 4 instancias y el generador en otra máquina; métricas p95 en Actuator.
8. **`@Version` en `asociado`** y reintento acotado ante 409.

## 6. Limitaciones conocidas (decirlas antes de que las encuentren)

- **No hay pantalla**, así que no hay evidencia de WCAG ni de LCP.
- **La medición de carga** fue local, a 7,5 peticiones por segundo y no 8 (temporizador de Windows). El p99 del POST llegó a 664 ms por el calentamiento de la JVM.
- **Una pagadora que no está en el catálogo** responde 422 `PAGADORA_SIN_CONVENIO` aunque el monto también esté fuera de rango (se evalúa antes que los rangos).
- **El 401/403 de la cadena** sale sin cuerpo; el 401 del handler sí trae `ProblemDetail`.
- **La consulta muestra los datos actuales del asociado** junto a una oferta calculada con los de la radicación (decisión del ADR-011).
- **Con 50 % + 1 peso**, el mensaje dice «0.5000 supera 0.50» porque muestra el valor redondeado. La decisión es correcta: se compara exacto.
- **Los ids son secuenciales** y se pueden adivinar. La protección es el filtro por agencia, no ocultarlos.

## 7. Uso de la IA

- **Qué se delegó:** con Claude Code y agentes con roles separados:
  - el planificador analizó el enunciado y propuso el plan y los ADR;
  - el desarrollador implementó por tareas;
  - el tester escribió las pruebas sin tocar producción;
  - el revisor auditó contra los criterios, en solo lectura.

  Los documentos de CRED-203 y la medición también se hicieron con IA.
- **Cómo se verificó:**
  - El ejemplo del Anexo C se calculó a mano antes de codificar: (1,0145)^36 = 1,6790895 → 717.042,37.
  - Cada tarea se cerró con evidencia real: compilación, curl contra la app y MySQL, y consultas a la BD (por ejemplo, el conteo de filas antes y después del 422).
  - Las pruebas se corrieron desde cero (`--rerun-tasks`): 91 al entregar, 143 con el login.
  - La medición de carga se hizo sobre la app real.
  - El revisor recorrió el código con greps (bloqueos, imports de framework en el dominio, datos personales en logs).
- **Qué se corrigió de lo generado:**
  - el nombre `total_apagar`;
  - el 500 que debía ser 401;
  - dos supuestos equivocados en pruebas de seguridad;
  - el `toString()` de records con datos personales;
  - un `map` que podía recibir `null` en los consecutivos;
  - una imprecisión en la guía de extensión;
  - un commit que mezcló archivos de dos agentes, ya separado.
- **Compromiso:** cada línea entregada la puedo recorrer y explicar. Antes de la sesión, hay que repasar `SimuladorLibranza`, `RadicarSolicitudUseCase`, `ConsultarSolicitudUseCase`, `IniciarSesionUseCase`, `CredencialesConfiguracionAdapter`, `JwtEmisorAdapter`, `JwtConfig` y `SeguridadConfig`, y el árbol de paquetes nuevo.

---

## 8. Chuleta de 30 segundos

- **724.042** = 717.042 de capital e intereses + 7.000 de seguro de vida (20.000.000 × 0,35 ‰).
- **0,3986** = (950.000 + 724.042) ÷ 4.200.000.
- **26.065.512** = 724.042 × 36.
- **Fuga del 1 de diciembre:** caché con llave `id`, delante de la autorización. Prueba: log 09:14:20 HIT para AG-07. Contraprueba: 09:41:07 MISS → 404. Duró de 07:12 a 11:02 (3 h 50 min) y afectó 19 solicitudes.
- **Petición de las 15:40:** medir primero (el GET ya da p95 de 20 ms). Si aun así hace falta caché: llave `(agencia, id)` o caché detrás de la autorización, sin datos personales, sin el estado, con tamaño máximo, TTL corto y la prueba de acceso cruzado como compuerta.
