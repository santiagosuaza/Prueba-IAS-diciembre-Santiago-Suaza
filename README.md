# Radicación de crédito de libranza: Cooperativa Trébol Andino

Ejercicio técnico DD-FS-20261211-libz. Este repositorio entrega:

- **CRED-201:** API de radicación (`POST /solicitudes`) y de consulta (`GET /solicitudes/{id}`), aislada por agencia, con persistencia y pruebas.
- **CRED-203:** [POSTMORTEM.md](POSTMORTEM.md), [MATRIZ-RIESGOS.md](MATRIZ-RIESGOS.md) y [COMO-EXTENDER.md](COMO-EXTENDER.md).
- **CRED-202 (pantalla):** no se construyó; se recortó por prioridad. El motivo y el diseño propuesto están en [ADR-013](docs/adr/ADR-013-lo-que-se-decide-no-hacer.md).

Las decisiones están en [docs/adr/](docs/adr/) (índice en [docs/DECISIONES.md](docs/DECISIONES.md)) y el registro de tiempos en [BITACORA.md](BITACORA.md).

## Probar con un solo comando

Solo necesita Java 21. No hacen falta Docker ni la base de datos: las pruebas son unitarias ([ADR-001](docs/adr/ADR-001-pruebas-unitarias-por-capa-sin-contexto-spring.md)).

```powershell
cd prueba; .\gradlew.bat test
```

En Linux o macOS: `cd prueba && ./gradlew test`. El reporte queda en `prueba/build/reports/tests/test/index.html`.

## Instalar y ejecutar

**Requisitos:** Java 21, Docker Desktop y Node 18 o superior (este último solo para la medición de carga). Los comandos son de PowerShell y se ejecutan desde la raíz del repositorio.

```powershell
# 1. Base de datos MySQL 8.4 (contenedor pt-mysql; usuario app/app, BD app)
copy .env.example .env
docker compose up -d

# 2. Secreto del token (opcional en local: sin él se usa un valor por defecto de desarrollo). En cualquier otro entorno defina uno propio de al menos 32 bytes.
$env:JWT_SECRET = "un-secreto-local-de-al-menos-32-bytes-0123"

# 3. Arrancar la API en http://localhost:8080
cd prueba; .\gradlew.bat bootRun
```

Al arrancar, Flyway crea las tablas y carga la semilla del Anexo B. El contrato se puede ver en Swagger: <http://localhost:8080/swagger-ui.html>.

> En Git Bash, `gradlew.bat` falla porque la carpeta tiene un espacio (`Prueba IAS`). Use PowerShell.

## Obtener un token

La forma principal es `POST /auth/login` (público, [ADR-018](docs/adr/ADR-018-endpoint-de-login.md)). Responde `{access_token, token_type: "Bearer", expires_in: 28800}`; el token es un JWT HS256 con `sub`, `agencia` y `rol`, válido 8 horas y firmado con `JWT_SECRET`.

```powershell
# Opción 1: Invoke-RestMethod guarda el token directamente en $env:TOKEN
$env:TOKEN = (Invoke-RestMethod -Method Post http://localhost:8080/auth/login `
  -ContentType "application/json" -Body '{"usuario":"a.mejia","clave":"demo1234"}').access_token

# Opción 2: curl.exe con el body en un archivo (evita el escape de comillas de PowerShell)
'{"usuario":"a.mejia","clave":"demo1234"}' | Out-File -Encoding ascii login.json
curl.exe -s -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" -d "@login.json"
```

Usuarios de demostración (en `application.yml`, la clave solo como hash BCrypt; en producción se usaría el IdP corporativo):

| Usuario | Agencia | Rol | Clave |
|---|---|---|---|
| `l.rendon` | AG-12 | ANALISTA | `demo1234` |
| `a.mejia` | AG-12 | ANALISTA | `demo1234` |
| `p.vargas` | AG-07 | ANALISTA | `demo1234` |
| `m.quintero` | AG-03 | ANALISTA | `demo1234` |
| `x.auditor` | AG-12 | AUDITOR (recibe 403 en `/solicitudes`) | `demo1234` |

Usuario inexistente o clave incorrecta → 401 con el mismo cuerpo («Usuario o clave incorrectos»); campos vacíos → 400.

Alternativa sin la API arriba ([ADR-006](docs/adr/ADR-006-jwt-hs256-local-sin-endpoint-de-login.md)): la tarea Gradle `generarToken` firma con el mismo `JWT_SECRET`:

```powershell
cd prueba
$env:TOKEN = .\gradlew.bat -q generarToken --args="l.rendon AG-12 ANALISTA"   # sub, agencia, rol
```

## Ejemplos

**Postman:** importa [`postman/radicacion-libranza.postman_collection.json`](postman/radicacion-libranza.postman_collection.json). Ejecuta primero la carpeta «1. Login» (guarda los tokens en variables) y luego cualquier otra petición; cada una trae su prueba del código esperado.

```powershell
# Radicar el ejemplo del Anexo C → 201 con cuota_total 724042
curl.exe -s -X POST http://localhost:8080/solicitudes `
  -H "Authorization: Bearer $env:TOKEN" -H "Content-Type: application/json" `
  -d '{\"asociado\":{\"tipo_documento\":\"CC\",\"documento\":\"1020456789\",\"nombres\":\"Natalia Ospina Cárdenas\",\"celular\":\"3157782210\",\"correo\":\"natalia.ospina@correo.co\",\"pagadora_id\":\"PAG-02\",\"fecha_ingreso\":\"2024-06-01\",\"tipo_contrato\":\"INDEFINIDO\",\"salario_neto\":4200000,\"descuentos_vigentes\":950000},\"monto\":20000000,\"plazo_meses\":36}'

# Consultar una solicitud de la semilla (AG-12) → 200, con documento y celular enmascarados y el estado calculado
curl.exe -s http://localhost:8080/solicitudes/SOL-26-003989 -H "Authorization: Bearer $env:TOKEN"

# La misma consulta con un analista de otra agencia → 404, igual que si el id no existiera
$env:TOKEN_AG07 = (Invoke-RestMethod -Method Post http://localhost:8080/auth/login `
  -ContentType "application/json" -Body '{"usuario":"p.vargas","clave":"demo1234"}').access_token
curl.exe -s -i http://localhost:8080/solicitudes/SOL-26-003989 -H "Authorization: Bearer $env:TOKEN_AG07"
```

| Código | Cuándo |
|---|---|
| 201 | Radicada (con `advertencias: ["COMPROMISO_ALTO"]` si el compromiso supera el 40 %) |
| 400 | Datos inválidos: `errores: [{campo, motivo}]` |
| 401 / 403 | Sin token o token inválido / rol distinto de `ANALISTA`. En `/auth/login`, 401 si el usuario o la clave no coinciden |
| 404 | La solicitud no existe, es de otra agencia o el id está mal formado (respuesta idéntica en los tres casos) |
| 422 | `{codigo, detalle}`: `CAPACIDAD_INSUFICIENTE`, `SEGMENTO_NO_FINANCIABLE` o `PAGADORA_SIN_CONVENIO`. No se guarda nada |

## Medición de rendimiento

Con la API arriba y `$env:TOKEN` definido, desde la raíz:

```powershell
node carga/radicar-8rps.mjs                                               # POST: 8/s durante 60 s, meta p95 < 300 ms
$env:MODO="get"; $env:ID="SOL-26-003989"; node carga/radicar-8rps.mjs     # GET: meta p95 < 150 ms
```

Resultado registrado: POST con p95 de **50,1 ms** y 100 % de respuestas 201; GET con p95 de **20,0 ms**. Las salidas están en [docs/evidencia/](docs/evidencia/) y los límites de la medición en [ADR-014](docs/adr/ADR-014-verificacion-que-se-probo-y-que-no.md).

## Arquitectura

Arquitectura hexagonal (puertos y adaptadores) sobre Spring Boot 4 con WebFlux, R2DBC y MySQL 8.4 ([ADR-003](docs/adr/ADR-003-stack-java-webflux-r2dbc-mysql.md)). Código en `prueba/src/main/java/com/ias/prueba/`:

| Capa | Qué contiene |
|---|---|
| `domain/model/<agregado>` | Las reglas del producto, sin Spring, un paquete por agregado: `libranza` (`SimuladorLibranza`, `CuotaFrancesa`, `Compromiso`, `ParametrosLibranza`), `seguro` (`ReglaSeguro` y sus implementaciones), `solicitud` (vencimiento, estado y visibilidad por agencia), `asociado`, `pagadora` (`Segmento`) y `analista` |
| `domain/model/<agregado>/gateways` | Puertos que el dominio necesita, junto a su agregado: repositorios de asociado y solicitud, consecutivos y catálogo de pagadoras |
| `domain/exception` | Excepciones de negocio compartidas (404, 422, 400) |
| `application/usecase/solicitud` | `RadicarSolicitudUseCase` y `ConsultarSolicitudUseCase`: orquestan y definen la transacción |
| `infrastructure/entrypoints/web/solicitud` | Controller, DTOs de entrada y salida y mappers REST |
| `infrastructure/entrypoints/web/error` | `GlobalExceptionHandler` (respuestas `ProblemDetail`) y el formato de errores de validación |
| `infrastructure/drivenadapters/r2dbc/<agregado>` | Entidades, repositorios R2DBC, adaptadores y mappers de persistencia |
| `infrastructure/drivenadapters/configuracion` | Catálogo de pagadoras leído de `application.yml` |
| `infrastructure/security` | Validación del JWT, conversión del rol y obtención del analista autenticado |
| `infrastructure/config` | Parámetros del Anexo A y armado de beans |

Para seguir un concepto, por ejemplo «solicitud», se abre la carpeta con ese nombre en cada capa ([ADR-017](docs/adr/ADR-017-paquetes-por-agregado.md)).

Decisiones clave:

- **Aislamiento por agencia:** la agencia sale del token y va dentro del `WHERE` de la consulta; el dominio la vuelve a verificar ([ADR-007](docs/adr/ADR-007-aislamiento-por-agencia-en-consulta-y-dominio.md)).
- **Sin caché** en la consulta ([ADR-008](docs/adr/ADR-008-sin-cache-en-la-consulta.md)).
- **Estado `VIGENTE`/`VENCIDA` calculado al leer**, con el reloj de Bogotá ([ADR-011](docs/adr/ADR-011-foto-de-la-oferta-y-estado-calculado-al-leer.md)).
- **Dinero en `BigDecimal`**, redondeado con `HALF_UP` a peso entero ([ADR-009](docs/adr/ADR-009-bigdecimal-y-redondeo-half-up-por-componente.md)).

## Supuestos

Están en [ADR-012](docs/adr/ADR-012-supuestos-ante-ambiguedades.md). Los principales:

- Si el asociado ya existe, se actualizan sus datos laborales **y su contacto**.
- Una pagadora que no está en el catálogo responde `PAGADORA_SIN_CONVENIO`.
- Con 12 meses exactos de antigüedad, el asociado ya no sube de segmento.
- El correo no se enmascara.
