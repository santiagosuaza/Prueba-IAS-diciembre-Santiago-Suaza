# Servicio de reembolsos — Pulso Seguros de Salud

Servicio que reemplaza la radicación de reembolsos de Pulso Seguros de Salud. El asegurado radica desde la app la factura de un servicio que pagó fuera de la red. El servicio decide la cobertura con las reglas de la compañía, liquida el deducible y el coaseguro y paga **una sola vez** por medio del Banco Cordillera. El auditor médico resuelve los casos en revisión. Asegurados, auditores y operaciones consultan el estado, cada uno con los datos que le corresponde ver.

Prueba técnica DS-BE-20261119-a8nv. Entregables: [DECISIONES.md](DECISIONES.md) · [INCIDENTE.md](INCIDENTE.md) · [RIESGOS.md](RIESGOS.md) · [GUIA-EXTENSION.md](GUIA-EXTENSION.md) · [colección Postman](postman/reembolsos.postman_collection.json).

## Probar con un solo comando

Desde la raíz del repositorio, en PowerShell:

```powershell
cd prueba; .\gradlew.bat test
```

En Linux o macOS: `cd prueba && ./gradlew test`. No necesita la base de datos ni Docker: son pruebas unitarias por capa más la prueba de contrato del banco, que levanta un servidor HTTP en memoria.

Salida esperada (ejecución real del 2026-12-14):

```
> Task :test
BUILD SUCCESSFUL in 27s
```

**300 pruebas, 0 fallos, 0 omitidas** (suma de `prueba/build/test-results/test/*.xml`). El reporte HTML queda en `prueba/build/reports/tests/test/index.html`.

## Instalar y ejecutar

Requisitos: Java 21 y Docker. Gradle viene con el wrapper; no hay que instalarlo.

1. Levantar MySQL 8.4 (contenedor `pt-mysql`, base `app`, usuario `app`):
   ```powershell
   docker compose up -d
   ```
   El `docker-compose.yml` también levanta Redis y Adminer; el servicio no los usa ([DECISIONES.md](DECISIONES.md), D-15).
2. Arrancar el servicio. Flyway crea las tablas y carga los datos de 4.1 al arrancar (migraciones V1, V2 y V3):
   ```powershell
   cd prueba
   .\gradlew.bat bootRun
   ```
   Queda en `http://localhost:8080`. Para otro puerto: `.\gradlew.bat bootRun --args=--server.port=8092`.
3. Comprobar: `curl.exe http://localhost:8080/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`.

### Variables de entorno

| Variable | Por defecto | Uso |
|---|---|---|
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | Servidor MySQL |
| `DB_NAME` | `app` | Base de datos |
| `DB_USER` / `DB_PASSWORD` | `app` / `app` (**solo local**, el del contenedor de desarrollo) | Credenciales; en cualquier otro ambiente van por variable de entorno o gestor de secretos (riesgo R13) |
| `BANCO_URL` | `http://localhost:9090` | URL del Banco Cordillera; solo se usa con `banco.modo: http` |

El banco se elige con `banco.modo` en `application.yml`: `simulado` (por defecto, en memoria) o `http` (cliente real). Parámetros del procesador de pagos: `banco.intervalo: 10s`, `banco.lote: 20`, `banco.pausa-entre-pagos: 400ms`, `banco.timeout: 10s`.

## Autenticación (simulada)

Como define el enunciado, cada petición trae el encabezado `X-Usuario` con `rol:codigo`. No hay login ni token ([DECISIONES.md](DECISIONES.md), D-04).

| Rol | Ejemplo | Puede |
|---|---|---|
| Asegurado | `X-Usuario: asegurado:R-201` | Radicar para sí mismo y consultar sus reembolsos |
| Auditor médico | `X-Usuario: auditor:AM-07` | Consultar cualquier reembolso (con diagnóstico) y resolver los que están en revisión |
| Operaciones | `X-Usuario: operaciones:OP-02` | Consultar cualquier reembolso sin diagnóstico |

Sin encabezado, con otro formato o con otro rol: **401**.

## Endpoints

| Método | Ruta | Rol | Respuestas |
|---|---|---|---|
| POST | `/reembolsos` (encabezado `Idempotency-Key` obligatorio) | Asegurado, para sí mismo | 201 creado (con `Location`) · 200 reenvío con la misma clave · 400 datos inválidos · 401 · 403 · 404 asegurado inexistente · 409 factura repetida o clave reutilizada con otra factura |
| GET | `/reembolsos/{reembolso}` | Dueño, auditor, operaciones | 200 · 401 · 404 inexistente o ajeno |
| POST | `/reembolsos/{reembolso}/revision` | Auditor | 200 · 400 · 401 · 403 · 404 · 409 no está en revisión · 422 valor reconocido inválido o fuera de vigencia |
| GET | `/actuator/health` | — | 200 |

Swagger UI: `http://localhost:8080/swagger-ui.html` · OpenAPI: `http://localhost:8080/v3/api-docs`. Los errores siguen RFC 7807 (`application/problem+json`) con un `codigo` estable y sin detalles técnicos.

## Ejemplos (PowerShell)

PowerShell 5.1 quita las comillas internas de un JSON pasado a `curl.exe`, así que el cuerpo se manda desde un archivo. Las respuestas de abajo son reales (2026-12-14, base de pruebas). En una base recién cargada el código del reembolso será `RE-7109`.

### Radicar (201)

R-201 (plan esencial) ya consumió su deducible del año (400.000), así que solo aplica el coaseguro del 20 %.

```powershell
$base = "http://localhost:8080"
$archivo = Join-Path $env:TEMP "radicar.json"
Set-Content $archivo -Encoding ascii -Value '{"asegurado":"R-201","cufe":"d1e2f3a4b5c6d7e8","nit_prestador":"901118274-5","cups":"890202","cantidad":1,"diagnostico":"M54.5","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01","valor_pagado":200000}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "$base/reembolsos" -H "Content-Type: application/json" -H "X-Usuario: asegurado:R-201" -H "Idempotency-Key: readme-1" --data-binary "@$archivo"
```

```
{"reembolso":"RE-7469","decision":"aprobado","motivo":"cubierto","valor_reconocido":180000,"deducible_aplicado":0,"coaseguro":36000,"valor_a_pagar":144000,"estado":"pago_en_proceso"}
HTTP 201
```

Cálculo: reconocido = min(200.000; 180.000 × 1) = 180.000 · deducible = min(180.000; 400.000 − 400.000) = 0 · coaseguro = 20 % × 180.000 = 36.000 · a pagar = 180.000 − 0 − 36.000 = 144.000. El pago lo hace después el procesador programado; el estado pasa a `pagado` en los siguientes ciclos de 10 s.

### Errores clave

| Caso | Cómo | Respuesta real |
|---|---|---|
| Reenvío de la app (misma `Idempotency-Key`) | Repetir el comando anterior | `HTTP 200` con el mismo cuerpo `RE-7469`; no crea otro reembolso |
| La misma factura con el CUFE en mayúsculas y otra clave | `cufe` = `D1E2F3A4B5C6D7E8`, `Idempotency-Key: readme-2` | `HTTP 409` `{"codigo":"FACTURA_REPETIDA","reembolso_existente":"RE-7469",…}` |
| El CUFE de RE-7103 en mayúsculas (caso del enunciado) | `cufe` = `B7E05C19D4A28F60` con R-201 | `HTTP 409` con `reembolso_existente: "RE-7103"` ([docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md)) |
| Radicar para otro asegurado | `X-Usuario: asegurado:R-202` con `asegurado: R-201` | `HTTP 403` `ACCESO_DENEGADO` |
| Sin `X-Usuario` | — | `HTTP 401` `NO_AUTENTICADO` |

### Consultar (200, según el rol)

```powershell
curl.exe -s "$base/reembolsos/RE-7102" -H "X-Usuario: operaciones:OP-02"
```

```
{"reembolso":"RE-7102","asegurado":"R-201","documento":"******4128","cufe":"4fa2b9d01c7e6a33","nit_prestador":"901118274-5","cups":"890202","cantidad":1,"fecha_servicio":"2026-10-20","fecha_factura":"2026-10-20","fecha_radicacion":"2026-11-03","valor_pagado":250000,"decision":"aprobado","motivo":"cubierto","estado":"cerrado_sin_pago","liquidacion":{"valor_reconocido":180000,"deducible_aplicado":180000,"coaseguro":0,"valor_a_pagar":0},"pago":{"cuenta_destino":"******9031","tipo_cuenta":"ahorros"}}
```

Operaciones no ve `diagnostico`; documento y cuenta salen con los últimos 4 dígitos. Con `X-Usuario: auditor:AM-07` la misma respuesta incluye `"diagnostico":"M54.5"`. Con `X-Usuario: asegurado:R-202` (no es el dueño): `HTTP 404` `REEMBOLSO_NO_ENCONTRADO`.

### Resolver una revisión (auditor)

RE-7107 queda `en_revision` porque su CUPS (871121) no está en el tarifario. Con los datos de 4.1 recién cargados:

```powershell
Set-Content $archivo -Encoding ascii -Value '{"decision":"aprobar","valor_reconocido":150000,"motivo":"soporte medico valido"}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "$base/reembolsos/RE-7107/revision" -H "Content-Type: application/json" -H "X-Usuario: auditor:AM-07" --data-binary "@$archivo"
```

```
{"reembolso":"RE-7107","decision":"aprobado","motivo":"soporte medico valido","valor_reconocido":150000,"deducible_aplicado":150000,"coaseguro":0,"valor_a_pagar":0,"estado":"cerrado_sin_pago"}
HTTP 200
```

R-206 (plus) tiene todo su deducible disponible (200.000): se aplican 150.000 y no queda nada por pagar. Otros casos: `valor_reconocido` 200.000 (mayor que lo pagado, 180.000) → `422 VALOR_RECONOCIDO_INVALIDO`; repetir la revisión → `409 REEMBOLSO_NO_EN_REVISION`; `X-Usuario: operaciones:OP-02` → `403`. Salidas reales en [docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md), casos 16 a 23.

> La revisión cambia los datos. Para dejar la base `app` como en 4.1 hay que recrearla (`docker compose down -v` borra **todos** los datos locales y `docker compose up -d` la vuelve a crear).

### Colección Postman

`postman/reembolsos.postman_collection.json` (formato v2.1). Importar → seleccionar **No environment** → ejecutar en orden. No hay login: el rol va en las variables de colección `usuario_asegurado`, `usuario_otro_asegurado`, `usuario_auditor` y `usuario_operaciones`. La radicación genera un CUFE aleatorio en cada ejecución y guarda el código creado para la consulta. La variable `baseUrl` es `http://localhost:8080`.

## Arquitectura

Hexagonal por agregado, reactiva (WebFlux + R2DBC). El dominio no depende de Spring.

```mermaid
flowchart LR
    App[App del asegurado / auditor / operaciones] -->|HTTP + X-Usuario| C[ReembolsoController]
    C --> UC1[RadicarReembolsoUseCase]
    C --> UC2[ConsultarReembolsoUseCase]
    C --> UC3[ResolverRevisionUseCase]
    S[ProcesadorPagosScheduler<br/>cada 10 s] --> UC4[ProcesarPagosPendientesUseCase<br/>sin transacción]
    UC1 & UC2 & UC3 & UC4 --> D[Dominio: Reembolso, Asegurado, Tarifa,<br/>reglas como Strategy, Usuario]
    UC1 & UC2 & UC3 & UC4 --> P[(Puertos)]
    P --> R2[Adaptadores R2DBC] --> DB[(MySQL 8.4)]
    P --> B[BancoCordilleraHttpAdapter<br/>o simulado] --> BC[Banco Cordillera]
```

Flujo del pago (la clave para no pagar dos veces): el POST decide y guarda `pago_en_proceso` en una transacción corta, **sin llamar al banco**. El procesador envía la transferencia con `referencia_cliente = "RE" + id` (también como `Idempotency-Key`) y luego la concilia con el GET del banco. Detalle en [INCIDENTE.md](INCIDENTE.md) §5.

```mermaid
erDiagram
    ASEGURADO ||--o{ REEMBOLSO : radica
    TARIFA |o..o{ REEMBOLSO : "cups (sin FK: puede no estar)"
    ASEGURADO {
        varchar asegurado PK
        varchar plan
        date inicio_vigencia
        date fin_vigencia
        decimal deducible_consumido
        decimal deducible_consumido_anterior
        varchar numero_cuenta
    }
    TARIFA {
        varchar cups PK
        varchar tipo_servicio
        decimal tarifa_unidad
    }
    REEMBOLSO {
        bigint id PK
        varchar asegurado FK
        varchar idempotency_key
        varchar cufe UK
        varchar estado
        decimal valor_a_pagar
        boolean pago_enviado
        bigint version
    }
```

Restricciones clave en `V1__crear_tablas.sql`: `UNIQUE (cufe)` + `CHECK (cufe = LOWER(cufe))`, `UNIQUE (asegurado, idempotency_key)`, `CHECK` del deducible anual por plan e índice `(estado, id)` para el procesador.

Estructura de `prueba/src/main/java/com/ias/prueba/`:

| Paquete | Contenido |
|---|---|
| `domain/model/{asegurado,tarifa,reembolso,pago,usuario,comun}` | Modelo, reglas y puertos (`gateways/`) |
| `domain/model/reembolso/reglas` | `ReglaPlazo`, `ReglaVigencia`, `ReglaTarifa`, `ReglaCoberturaPlan`, `EvaluadorRadicacion` |
| `application/usecase/{reembolso,pago}` | Un caso de uso por clase |
| `infrastructure/entrypoints/{web,scheduler}` | Controller, DTO, mappers, manejo de errores y el disparador de pagos |
| `infrastructure/drivenadapters/{r2dbc,bancocordillera}` | Persistencia y cliente del banco (real y simulado) |
| `infrastructure/{config,security}` | Beans, reloj de Bogotá, `X-Usuario` → `Usuario` |

## Mapa de requisitos → código → prueba

| Requisito | Dónde se implementa | Prueba |
|---|---|---|
| RF-01 radicar | `RadicarReembolsoUseCase`, `ReembolsoController.radicar` | `RadicarReembolsoUseCaseTest`, `ReembolsoControllerTest` |
| RF-02 consultar por rol | `ConsultarReembolsoUseCase`, `DetalleReembolsoRestMapper` | `ConsultarReembolsoUseCaseTest`, `DetalleReembolsoRestMapperTest` |
| RF-03 revisión del auditor | `ResolverRevisionUseCase`, `ResolucionRevision` | `ResolverRevisionUseCaseTest`, `ResolucionRevisionTest` |
| RF-04 datos de 4.1 | `V2__datos_iniciales.sql`, `V3__reembolsos_de_ejemplo.sql` | Verificación manual ([docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md)) |
| RF-06 los 8 reembolsos de 4.1 en orden | `EvaluadorRadicacion` y reglas | `EvaluadorRadicacionTest.dadoLos8ReembolsosDe41EnOrden_cuandoSeResuelven_entoncesCadaUnoCoincideConElOraculo` |
| RN-01 factura repetida (mayúsculas) | `Cufe`, `uk_reembolso_cufe`, `findByCufe` | `CufeTest`, `RadicarReembolsoUseCaseTest.dadoCufeYaRadicado_…`, `ReembolsoPersistenceAdapterTest.dadoDuplicateKeyYCufeExistente_…` |
| RN-02 plazo de 90 días | `ReglaPlazo` | `ReglasRadicacionTest.dadoDiasEntreServicioYRadicacion_cuandoSeEvaluaElPlazo_entoncesElDia90PasaYEl91SeNiega` |
| RN-03 vigencia actual o anterior | `ReglaVigencia`, `Asegurado` | `ReglasRadicacionTest`, `AseguradoTest` |
| RN-04 cobertura por plan | `ReglaCoberturaPlan`, `Plan` | `ReglasRadicacionTest.dadoUnPlanYUnCups_…` |
| RN-05 CUPS sin tarifa → revisión | `ReglaTarifa` | `EvaluadorRadicacionTest.dadoRe7107ConCupsFueraDelTarifario_…` |
| RN-06 a RN-09 liquidación | `Tarifa`, `Liquidacion`, `Asegurado.liquidar` | `TarifaTest`, `LiquidacionTest`, `AseguradoTest` |
| RN-11 acceso por rol | `Usuario` | `UsuarioTest`, `ReembolsoControllerTest` |
| RN-12 datos sensibles | `DetalleReembolsoRestMapper`, `Enmascarador`, `toString` enmascarados | `DetalleReembolsoRestMapperTest`, `DatosSensiblesToStringTest` |
| RN-14 idempotencia de la app | `RadicarReembolsoUseCase.radicarUnaVez`, `uk_reembolso_idem` | `RadicarReembolsoUseCaseTest.dadoMismaClave…` |
| RN-15 a RN-17 pago único y conciliación | `ProcesarPagosPendientesUseCase`, `CambioPago`, `Reembolso.referenciaCliente` | `ProcesarPagosPendientesUseCaseTest`, `CambioPagoPorRespuestaDelBancoTest` |
| RF-10 contrato con el banco | `BancoCordilleraHttpAdapter` | `BancoCordilleraHttpAdapterContratoTest` |
| Deducible concurrente | `AseguradoR2dbcRepository` (`FOR UPDATE`) | Manual ([docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md), caso 24) |

## Medición del endpoint más exigido

Con la app arriba, desde `prueba/`:

```powershell
.\gradlew.bat -q medirRadicacion --args="http://localhost:8080"
```

Radica a 6 por segundo durante 60 s (el pico de diciembre) y consulta a 20 por segundo durante 30 s. **Crea 360 reembolsos**: úsala contra una base de pruebas (`$env:DB_NAME = "app_t06"` antes de `bootRun`), no contra `app`. Resultado real (evidencia de 20:30): POST p95 **68 ms** (objetivo 3 s), GET p95 **28 ms** (objetivo 300 ms), 0 errores. Repetida al verificar este README (20:44, puerto 8092, base `app_t06`): POST p95 63 ms y GET p95 15 ms, 360 × 201 y 600 × 200. Detalle y límites en [RIESGOS.md](RIESGOS.md) y [docs/evidencia/medicion-radicacion.txt](docs/evidencia/medicion-radicacion.txt).

## Supuestos y fuera de alcance

Los supuestos S-01 a S-16 (CUFE de 16 a 96 caracteres, fecha de radicación del servidor, orden de las reglas, 404 al no dueño, datos enmascarados para todos…) están en [DECISIONES.md](DECISIONES.md#supuestos). Fuera de alcance: login/JWT, la lista paginada por asegurado (documentada en [GUIA-EXTENSION.md](GUIA-EXTENSION.md)), cifrado en reposo, calendario de días hábiles del banco y pruebas automáticas contra MySQL real (ver "Lo que dejé fuera y por qué" en [DECISIONES.md](DECISIONES.md)).
