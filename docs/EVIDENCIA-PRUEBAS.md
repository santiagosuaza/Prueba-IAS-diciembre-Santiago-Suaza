# Evidencia de pruebas

## Lote T-01 a T-03 (2026-12-14, 20:03 a 20:12)

### 1. Pruebas unitarias (`./gradlew test` desde `prueba/`)

```
> Task :compileTestJava
> Task :test
BUILD SUCCESSFUL in 45s
```

Resultado: 172 pruebas, 0 fallidas, 0 con error y 0 omitidas. Ninguna levanta el contexto de Spring (ADR-001).

| Clase | Pruebas | Qué cubre |
|---|---|---|
| `domain/model/reembolso/reglas/EvaluadorRadicacionTest` | 21 | RF-06: los 8 reembolsos de 4.1 radicados en orden y en su `fecha_radicacion`. Deducible acumulado (RE-7103 depende de RE-7102), vigencia anterior (RE-7105), consumido final por asegurado, orden de las reglas (S-03) y `fuera_de_vigencia` de R-203 |
| `domain/model/reembolso/reglas/ReglasRadicacionTest` | 22 | RN-02 con 0, 89, 90, 91 y 94 días. RN-03 con los extremos de la vigencia actual y la anterior. RN-05 y RN-04 por plan y CUPS |
| `domain/model/reembolso/LiquidacionTest` | 13 | RN-07 a RN-09: saldo 0, saldo exacto y saldo negativo. Redondeo HALF_UP (123.457 × 10 % = 12.346; 2,5 da 3). `requierePago` y valores negativos (422) |
| `domain/model/reembolso/CufeTest` | 10 | RN-01: el CUFE en mayúsculas es igual al de minúsculas. Longitudes 16 y 96 se aceptan; 15, 97 y caracteres no hexadecimales se rechazan. `toString` truncado |
| `domain/model/reembolso/ReembolsoTest` | 16 | RN-09 y RN-10: estados (a pagar 0, 1 y 704.000). S-05: negado en 0 y en revisión sin liquidación. Código `RE-7103`, misma factura y `toString` sin diagnóstico ni CUFE. Invariantes de la solicitud |
| `domain/model/asegurado/AseguradoTest` | 26 | RN-07: el consumido nunca supera el anual. RN-03: período ACTUAL o ANTERIOR. RN-04. Invariantes del consumido (-1 y 400.001). RN-12: enmascarado de documento y cuenta, y `toString` sin datos sensibles |
| `domain/model/tarifa/TarifaTest` | 10 | RN-06: min(pagado, tarifa × cantidad) con los valores de 4.1. Tarifa 0 o negativa |
| `domain/model/comun/EnmascaradorYCodigoEnumTest` | 8 | Enmascarado de valores cortos o vacíos. Códigos de enum en minúsculas |
| `domain/model/usuario/UsuarioTest` | 21 | RN-11: `desdeEncabezado` válido; `null`, vacío, `R-201`, `admin:X`, mayúsculas y otros formatos dan 401. `exigirAseguradoPropio` y `exigirAuditor` (403) |
| `infrastructure/security/UsuarioHeaderMapperTest` | 2 | Delegación al dominio |
| `infrastructure/entrypoints/web/error/NegocioExceptionHandlerTest` | 6 | 404, 422, 409, 401 y 403 con `codigo`. 409 con `reembolso_existente = "RE-7103"` |
| `infrastructure/entrypoints/web/error/TecnicoExceptionHandlerTest` | 13 | `WebExchangeBindException`: 400 con `errores[].campo` en snake_case. `ServerWebInputException`: 400. `DuplicateKeyException` y bloqueo optimista: 409 genérico. `ResponseStatusException` conserva su estado. 500 "Error interno" sin el mensaje técnico |
| `infrastructure/entrypoints/web/error/ManejadoresDeErrorWebTest` | 4 | `WebTestClient.bindToController` con los dos advices. Gana el de negocio (401 y 409, no 500) y el 500 sale sin `trace`, `exception` ni `message` |

### 2. Verificación manual (compensa R5)

La app se arrancó en el puerto 8091 contra `app_test` (el 8090 lo estaba usando otra instancia, que no se tocó):

```
DB_NAME=app_test ./gradlew bootRun --args=--server.port=8091
```

Log de arranque:
```
FlywayExecutor  : Database: jdbc:mysql://localhost:3306/app_test (MySQL 8.4)
DbValidate      : Successfully validated 3 migrations (execution time 00:00.059s)
DbMigrate       : Schema `app_test` is up to date. No migration necessary.
NettyWebServer  : Netty started on port 8091 (http)
PruebaApplication : Started PruebaApplication in 8.88 seconds
```

**Flyway (T-02):**
```
docker exec pt-mysql mysql -uapp -papp app_test -e "SELECT installed_rank,version,description,installed_on,success FROM flyway_schema_history"
1  1  crear tablas           2026-12-14 20:00:01  1
2  2  datos iniciales        2026-12-14 20:00:01  1
3  3  reembolsos de ejemplo  2026-12-14 20:00:01  1
```

**Datos de 4.1 contra el oráculo (ANALISIS §4.1).** Los ocho coinciden:
```
SELECT id,asegurado,cufe,decision,motivo,valor_reconocido,deducible_aplicado,coaseguro,valor_a_pagar,estado FROM reembolso ORDER BY id
7101 R-205 9c41e07ab2d3f518 aprobado    cubierto             140000 20000  24000  96000  pago_en_proceso
7102 R-201 4fa2b9d01c7e6a33 aprobado    cubierto             180000 180000 0      0      cerrado_sin_pago
7103 R-201 b7e05c19d4a28f60 aprobado    cubierto             950000 70000  176000 704000 pago_en_proceso
7104 R-204 0d93a6f2e81b4c75 aprobado    cubierto             280000 0      28000  252000 pago_en_proceso
7105 R-202 e2c8417b06f9d3a1 aprobado    cubierto             220000 0      22000  198000 pago_en_proceso
7106 R-203 5a1fd86c3e20b947 negado      fuera_de_plazo       0      0      0      0      negado
7107 R-206 c63b2e94f7a0185d en_revision cups_sin_tarifa      NULL   NULL   NULL   NULL   en_revision
7108 R-203 7f08d5b1a4c9e236 negado      servicio_no_cubierto 0      0      0      0      negado
7109 R-206 aa11bb22cc33dd44 aprobado    cubierto             180000 180000 0      0      cerrado_sin_pago   <- creado por la prueba de T-04 del desarrollador, no es de 4.1

SELECT asegurado,plan,deducible_consumido,deducible_consumido_anterior FROM asegurado
R-201 esencial 400000 400000   <- criterio T-02: 400000
R-202 plus     0      200000
R-203 esencial 380000 NULL
R-204 plus     200000 120000
R-205 esencial 400000 NULL
R-206 plus     180000 NULL     <- 0 en 4.1; 180000 por el 7109 del desarrollador
```

**CHECK del CUFE en minúsculas (T-02).** Se ejecutó dentro de una transacción con `ROLLBACK`:
```
START TRANSACTION; INSERT INTO reembolso (...) VALUES ('R-201','prueba-check','B7E05C19D4A28F60', ...); ROLLBACK;
ERROR 3819 (HY000) at line 1: Check constraint 'ck_reembolso_cufe' is violated.
```

**Actuator y errores sin fugas (T-01):**
```
GET /actuator/health -> 200 {"groups":["liveness","readiness"],"status":"UP"}
GET /actuator/info   -> 200 {}
GET /actuator/env    -> 404 application/problem+json {"status":404,"title":"Not Found"}
GET /no-existe       -> 404 application/problem+json {"status":404,"title":"Not Found"}
```

**Identidad y manejo de errores a través de `POST /reembolsos`.** Este endpoint ya existe por T-04, que está en curso. Se usó el body de RE-7103:
```
sin X-Usuario (con Idempotency-Key)           -> 401 {"detail":"Usuario no autenticado","status":401,"title":"No autenticado","codigo":"NO_AUTENTICADO"}
X-Usuario: R-201                              -> 401 (mismo cuerpo)
X-Usuario: admin:X                            -> 401 (mismo cuerpo)
asegurado:R-201, CUFE B7E05C19D4A28F60, otra clave -> 409 {"detail":"La factura ya fue radicada","status":409,"title":"Factura repetida","codigo":"FACTURA_REPETIDA","reembolso_existente":"RE-7103"}
asegurado:R-202 radicando para R-201          -> 403 {"detail":"No tiene permiso para esta operación","status":403,"title":"Acceso denegado","codigo":"ACCESO_DENEGADO"}
sin X-Usuario ni Idempotency-Key, body {}     -> 400 {"detail":"Datos de entrada inválidos",...,"errores":[{"campo":"peticion","motivo":"Cuerpo o encabezados inválidos"}]}
```
Después del 409 y del 403: `SELECT COUNT(*)` da 9 filas (no se creó ninguna) y el consumido de R-201 sigue en 400000.

Ninguna respuesta de error trae stacktrace, nombres de clase ni mensajes SQL.

**No verificado aquí:** la migración sobre una BD vacía en esta sesión. `app_test` ya estaba migrada a las 20:00:01 por otra instancia (lo prueba `installed_on`). Crear una BD nueva requería permisos de root, y no se hizo.

## Lote T-04 a T-06 (2026-12-14, 20:18 a 20:30)

### 1. Pruebas unitarias (`./gradlew test` desde `prueba/`)

`BUILD SUCCESSFUL`: 239 pruebas, 0 fallidas, 0 omitidas (67 nuevas en este lote).

| Clase de prueba (nueva) | Capa | Pruebas |
|---|---|---|
| `RadicarReembolsoUseCaseTest` | Caso de uso T-04 | 8 |
| `ConsultarReembolsoUseCaseTest` | Caso de uso T-05 | 6 |
| `ResolverRevisionUseCaseTest` | Caso de uso T-06 | 7 |
| `ResolucionRevisionTest` | Dominio T-06 (RN-13, RN-10) | 8 |
| `ReembolsoControllerTest` | Controller T-04..T-06 (`WebTestClient.bindToController`) | 19 |
| `ReembolsoRestMapperTest` | Mapper REST y DTO (`ignoreUnknown`) | 10 |
| `ReembolsoPersistenceAdapterTest` | Adaptador R2DBC | 5 |
| `ReembolsoPersistenceMapperTest` | Mapper de persistencia | 4 |

### 2. Verificación manual (compensa R5)

App en `:8091` (`DB_NAME=app_t04`, BD nueva migrada con Flyway V1..V3, datos de 4.1 sin tocar en `app`).
Ninguna respuesta de error trae stacktrace ni mensaje técnico; el log no tiene líneas `ERROR`.
Nota: RE-7103 aparece `pagado` con `id_transferencia` `SIM-2` porque el procesador de pagos simulado (T-07, en curso) ya corrió.

#### 1. Camino feliz: R-202 radica (con campo desconocido) -> 201
```
curl -i -X POST /reembolsos -H Content-Type:application/json -H X-Usuario: asegurado:R-202 -H Idempotency-Key: man-1 -d {"asegurado":"R-202","cufe":"aa11bb22cc33dd44","cups":"883512","valor_pagado":1200000,"nit_prestador":"830097145-2","cantidad":1,"diagnostico":"M23.2","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01","campo_desconocido":"x"}
HTTP/1.1 201 Created
Location: /reembolsos/RE-7109
Content-Type: application/json
Content-Length: 187

{"reembolso":"RE-7109","decision":"aprobado","motivo":"cubierto","valor_reconocido":950000,"deducible_aplicado":200000,"coaseguro":75000,"valor_a_pagar":675000,"estado":"pago_en_proceso"}
-> HTTP 201 http://localhost:8091/reembolsos/RE-7109
```
#### 2. Reenvio misma clave y misma factura -> 200 mismo reembolso
```
curl -X POST /reembolsos -H Content-Type:application/json -H X-Usuario: asegurado:R-202 -H Idempotency-Key: man-1 -d {"asegurado":"R-202","cufe":"aa11bb22cc33dd44","cups":"883512","valor_pagado":1200000,"nit_prestador":"830097145-2","cantidad":1,"diagnostico":"M23.2","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01","campo_desconocido":"x"}
{"reembolso":"RE-7109","decision":"aprobado","motivo":"cubierto","valor_reconocido":950000,"deducible_aplicado":200000,"coaseguro":75000,"valor_a_pagar":675000,"estado":"pago_en_proceso"}
-> HTTP 200 
```
#### 3. Misma clave con otro CUFE -> 409 IDEMPOTENCY_KEY_REUTILIZADA
```
curl -X POST /reembolsos -H Content-Type:application/json -H X-Usuario: asegurado:R-202 -H Idempotency-Key: man-1 -d {"asegurado":"R-202","cufe":"ee55ff66aa77bb88","cups":"883512","valor_pagado":1200000,"nit_prestador":"830097145-2","cantidad":1,"diagnostico":"M23.2","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01","campo_desconocido":"x"}
{"detail":"La Idempotency-Key ya se usó con otra factura","status":409,"title":"Conflicto","codigo":"IDEMPOTENCY_KEY_REUTILIZADA"}
-> HTTP 409 
```
#### 4. CUFE de RE-7103 con clave nueva -> 409 FACTURA_REPETIDA
```
curl -X POST /reembolsos -H Content-Type:application/json -H X-Usuario: asegurado:R-201 -H Idempotency-Key: man-2 -d {"asegurado":"R-201","cufe":"b7e05c19d4a28f60","cups":"883512","valor_pagado":1200000,"nit_prestador":"830097145-2","cantidad":1,"diagnostico":"M23.2","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01"}
{"detail":"La factura ya fue radicada","status":409,"title":"Factura repetida","codigo":"FACTURA_REPETIDA","reembolso_existente":"RE-7103"}
-> HTTP 409 
```
#### 5. Body invalido (cantidad 0) -> 400 con campo
```
curl -X POST /reembolsos -H Content-Type:application/json -H X-Usuario: asegurado:R-202 -H Idempotency-Key: man-3 -d {"asegurado":"R-202","cufe":"aa11bb22cc33dd44","cups":"883512","valor_pagado":1200000,"nit_prestador":"830097145-2","cantidad":0,"diagnostico":"M23.2","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01","campo_desconocido":"x"}
{"detail":"Datos de entrada inválidos","status":400,"title":"Solicitud inválida","errores":[{"campo":"cantidad","motivo":"debe ser mayor que 0"}]}
-> HTTP 400 
```
#### 6. Sin X-Usuario ni Idempotency-Key y body invalido -> 401
```
curl -X POST /reembolsos -H Content-Type:application/json -d {"cantidad":0}
{"detail":"Usuario no autenticado","status":401,"title":"No autenticado","codigo":"NO_AUTENTICADO"}
-> HTTP 401 
```
#### 7. R-202 radica para R-201 -> 403
```
curl -X POST /reembolsos -H Content-Type:application/json -H X-Usuario: asegurado:R-202 -H Idempotency-Key: man-4 -d {"asegurado":"R-201","cufe":"aa11bb22cc33dd44","cups":"883512","valor_pagado":1200000,"nit_prestador":"830097145-2","cantidad":1,"diagnostico":"M23.2","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01","campo_desconocido":"x"}
{"detail":"No tiene permiso para esta operación","status":403,"title":"Acceso denegado","codigo":"ACCESO_DENEGADO"}
-> HTTP 403 
```
#### 8. GET RE-7102 como operaciones -> 200 sin diagnostico, enmascarado
```
curl /reembolsos/RE-7102 -H X-Usuario: operaciones:OP-01
{"reembolso":"RE-7102","asegurado":"R-201","documento":"******4128","cufe":"4fa2b9d01c7e6a33","nit_prestador":"901118274-5","cups":"890202","cantidad":1,"fecha_servicio":"2026-10-20","fecha_factura":"2026-10-20","fecha_radicacion":"2026-11-03","valor_pagado":250000,"decision":"aprobado","motivo":"cubierto","estado":"cerrado_sin_pago","liquidacion":{"valor_reconocido":180000,"deducible_aplicado":180000,"coaseguro":0,"valor_a_pagar":0},"pago":{"cuenta_destino":"******9031","tipo_cuenta":"ahorros"}}
-> HTTP 200 
```
#### 9. GET RE-7102 como auditor -> 200 con diagnostico
```
curl /reembolsos/RE-7102 -H X-Usuario: auditor:A-01
{"reembolso":"RE-7102","asegurado":"R-201","documento":"******4128","cufe":"4fa2b9d01c7e6a33","nit_prestador":"901118274-5","cups":"890202","cantidad":1,"diagnostico":"M54.5","fecha_servicio":"2026-10-20","fecha_factura":"2026-10-20","fecha_radicacion":"2026-11-03","valor_pagado":250000,"decision":"aprobado","motivo":"cubierto","estado":"cerrado_sin_pago","liquidacion":{"valor_reconocido":180000,"deducible_aplicado":180000,"coaseguro":0,"valor_a_pagar":0},"pago":{"cuenta_destino":"******9031","tipo_cuenta":"ahorros"}}
-> HTTP 200 
```
#### 10. GET RE-7102 como asegurado ajeno R-202 -> 404
```
curl /reembolsos/RE-7102 -H X-Usuario: asegurado:R-202
{"detail":"El reembolso no existe","status":404,"title":"No encontrado","codigo":"REEMBOLSO_NO_ENCONTRADO"}
-> HTTP 404 
```
#### 11. GET RE-9999 -> 404
```
curl /reembolsos/RE-9999 -H X-Usuario: auditor:A-01
{"detail":"El reembolso no existe","status":404,"title":"No encontrado","codigo":"REEMBOLSO_NO_ENCONTRADO"}
-> HTTP 404 
```
#### 12. GET XX-1 -> 404
```
curl /reembolsos/XX-1 -H X-Usuario: auditor:A-01
{"detail":"El reembolso no existe","status":404,"title":"No encontrado","codigo":"REEMBOLSO_NO_ENCONTRADO"}
-> HTTP 404 
```
#### 13. GET sin X-Usuario -> 401
```
curl /reembolsos/RE-7102
{"detail":"Usuario no autenticado","status":401,"title":"No autenticado","codigo":"NO_AUTENTICADO"}
-> HTTP 401 
```
#### 14. GET RE-7103 -> referencia_cliente RE7103
```
curl /reembolsos/RE-7103 -H X-Usuario: asegurado:R-201
{"reembolso":"RE-7103","asegurado":"R-201","documento":"******4128","cufe":"b7e05c19d4a28f60","nit_prestador":"830097145-2","cups":"883512","cantidad":1,"diagnostico":"M23.2","fecha_servicio":"2026-10-28","fecha_factura":"2026-10-29","fecha_radicacion":"2026-11-05","valor_pagado":1200000,"decision":"aprobado","motivo":"cubierto","estado":"pagado","liquidacion":{"valor_reconocido":950000,"deducible_aplicado":70000,"coaseguro":176000,"valor_a_pagar":704000},"pago":{"referencia_cliente":"RE7103","id_transferencia":"SIM-2","cuenta_destino":"******9031","tipo_cuenta":"ahorros"}}
-> HTTP 200 
```
#### 15. GET RE-7107 -> en revision sin liquidacion
```
curl /reembolsos/RE-7107 -H X-Usuario: auditor:A-01
{"reembolso":"RE-7107","asegurado":"R-206","documento":"******8452","cufe":"c63b2e94f7a0185d","nit_prestador":"830114906-4","cups":"871121","cantidad":1,"diagnostico":"J18.9","fecha_servicio":"2026-11-08","fecha_factura":"2026-11-08","fecha_radicacion":"2026-11-13","valor_pagado":180000,"decision":"en_revision","motivo":"cups_sin_tarifa","estado":"en_revision","pago":{"cuenta_destino":"******8827","tipo_cuenta":"ahorros"}}
-> HTTP 200 
```
#### 16. Revision RE-7107 aprobar 200000 (> pagado) -> 422
```
curl -X POST /reembolsos/RE-7107/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"aprobar","valor_reconocido":200000,"motivo":"x"}
{"detail":"Al aprobar, el valor reconocido es obligatorio y no puede superar el valor pagado","status":422,"title":"Regla de negocio","codigo":"VALOR_RECONOCIDO_INVALIDO"}
-> HTTP 422 
```
#### 17. Revision aprobar sin valor -> 422
```
curl -X POST /reembolsos/RE-7107/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"aprobar","motivo":"x"}
{"detail":"Al aprobar, el valor reconocido es obligatorio y no puede superar el valor pagado","status":422,"title":"Regla de negocio","codigo":"VALOR_RECONOCIDO_INVALIDO"}
-> HTTP 422 
```
#### 18. Revision sin motivo -> 400
```
curl -X POST /reembolsos/RE-7107/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"negar"}
{"detail":"Datos de entrada inválidos","status":400,"title":"Solicitud inválida","errores":[{"campo":"motivo","motivo":"no debe estar vacío"}]}
-> HTTP 400 
```
#### 19. Revision por operaciones -> 403
```
curl -X POST /reembolsos/RE-7107/revision -H Content-Type:application/json -H X-Usuario: operaciones:OP-01 -d {"decision":"negar","motivo":"x"}
{"detail":"No tiene permiso para esta operación","status":403,"title":"Acceso denegado","codigo":"ACCESO_DENEGADO"}
-> HTTP 403 
```
#### 20. Revision RE-9999 -> 404
```
curl -X POST /reembolsos/RE-9999/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"negar","motivo":"x"}
{"detail":"El reembolso no existe","status":404,"title":"No encontrado","codigo":"REEMBOLSO_NO_ENCONTRADO"}
-> HTTP 404 
```
#### 21. Revision RE-7103 (no en revision) -> 409
```
curl -X POST /reembolsos/RE-7103/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"negar","motivo":"x"}
{"detail":"El reembolso no está en revisión","status":409,"title":"Conflicto","codigo":"REEMBOLSO_NO_EN_REVISION"}
-> HTTP 409 
```
#### 22. Revision RE-7107 aprobar 150000 -> 200 cerrado_sin_pago
```
curl -X POST /reembolsos/RE-7107/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"aprobar","valor_reconocido":150000,"motivo":"soporte medico valido"}
{"reembolso":"RE-7107","decision":"aprobado","motivo":"soporte medico valido","valor_reconocido":150000,"deducible_aplicado":150000,"coaseguro":0,"valor_a_pagar":0,"estado":"cerrado_sin_pago"}
-> HTTP 200 
```
#### 23. Repetir la revision -> 409 REEMBOLSO_NO_EN_REVISION
```
curl -X POST /reembolsos/RE-7107/revision -H Content-Type:application/json -H X-Usuario: auditor:A-01 -d {"decision":"negar","motivo":"x"}
{"detail":"El reembolso no está en revisión","status":409,"title":"Conflicto","codigo":"REEMBOLSO_NO_EN_REVISION"}
-> HTTP 409 
```

#### 24. Concurrencia: dos radicaciones simultáneas de R-206 (saldo de deducible 50.000)

Antes: `R-206 deducible_consumido = 150000` (tras aprobar RE-7107). Dos `curl` en paralelo (`&` + `wait`), claves `conc-1` y `conc-2`, CUPS 890202 (reconoce 180.000):
```
{"reembolso":"RE-7110",...,"valor_reconocido":180000,"deducible_aplicado":50000,"coaseguro":13000,"valor_a_pagar":117000,"estado":"pago_en_proceso"} -> HTTP 201
{"reembolso":"RE-7111",...,"valor_reconocido":180000,"deducible_aplicado":0,"coaseguro":18000,"valor_a_pagar":162000,"estado":"pago_en_proceso"} -> HTTP 201
```
Después (`select ... from app_t04.asegurado / reembolso`):
```
R-206   200000          <- 150000 + 50000: el deducible anual (plus, 200000) no se aplicó de más
7107    150000  0      0
7110    50000   13000  117000
7111    0       18000  162000
```
El `SELECT ... FOR UPDATE` serializa las dos transacciones: la segunda ve el saldo ya consumido.

## T-07 / T-08: pago resiliente, conciliación y datos sensibles (verificación manual, 2026-12-14 20:35-20:38)

App en el puerto 8091 contra `app_t04` (`DB_NAME=app_t04 ./gradlew bootRun --args="--server.port=8091 ..."`). Body con diagnóstico `M54.5` y un campo desconocido `campo_desconocido` (se acepta).

#### 25. Banco simulado (`--banco.intervalo=5s`): radicar → enviar → conciliar → pagado
```
curl -X POST /reembolsos -H X-Usuario: asegurado:R-201 -H Idempotency-Key: t07-manual-1 --data-binary @radicar.json
{"reembolso":"RE-7112","decision":"aprobado",...,"valor_a_pagar":760000,"estado":"pago_en_proceso"}  -> HTTP 201
GET /reembolsos/RE-7112 (operaciones:OP-02), inmediato: "estado":"pago_en_proceso","pago":{"referencia_cliente":"RE7112","cuenta_destino":"******9031","tipo_cuenta":"ahorros"}  (sin diagnostico)
BD: 7112  pago_en_proceso  pago_enviado=0  id_transferencia=NULL  version=0
-- 12 s después --
GET /reembolsos/RE-7112: "estado":"pagado","pago":{"referencia_cliente":"RE7112","id_transferencia":"SIM-1",...}  -> HTTP 200
BD: 7112  pagado  pago_enviado=1  id_transferencia=SIM-1  version=2
Log: 20:36:05 Pago actualizado reembolso=RE-7112 estado=PAGO_EN_PROCESO   (ciclo 1: POST aceptado)
     20:36:10 Pago actualizado reembolso=RE-7112 estado=PAGADO            (ciclo 2: GET exitosa)
```

#### 26. Banco caído (`--banco.modo=http --banco.url=http://localhost:9 --banco.timeout=1s --banco.intervalo=3s`): RN-16
```
POST /reembolsos (Idempotency-Key t07-manual-2) -> 201 RE-7113 pago_en_proceso
BD tras 3 ciclos: 7113  pago_en_proceso  pago_enviado=0  id_transferencia=NULL  version=0   <- no se tocó
Log (WARN, una línea por ciclo, sin stacktrace):
20:36:59 WARN ... Banco no disponible, se reintenta en el siguiente ciclo reembolso=RE-7113 causa=Sin respuesta válida del banco: WebClientRequestException
20:37:02 WARN ... (igual)
20:37:06 WARN ... (igual)
```
El scheduler no se cae y reintenta en cada ciclo; la referencia es determinística (`RE7113`), cubierta con `ArgumentCaptor` en `ProcesarPagosPendientesUseCaseTest`.

#### 27. Errores sin fugas
```
GET /reembolsos/RE-99999 -> 404 {"detail":"El reembolso no existe","status":404,"title":"No encontrado","codigo":"REEMBOLSO_NO_ENCONTRADO"}
POST /reembolsos {"asegurado":"R-201"} -> 400 {"detail":"Datos de entrada inválidos",...,"errores":[{"campo":"cups","motivo":"no debe estar vacío"},...]}
```
Sin stacktrace ni mensaje técnico.

#### 28. T-08 / RNF-05: logs sin datos sensibles
`grep -cE "M54.5|4521889031|1036654128|<cufe enviado>"` sobre el log completo de las dos ejecuciones: **0** coincidencias en ambas.

#### Contrato con el banco (unitario, stub reactor-netty en puerto 0)
`BancoCordilleraHttpAdapterContratoTest` (15 casos): POST `/pagos/v2/transferencias` con `Idempotency-Key: RE7103` y exactamente los 5 campos snake_case; 202 → ACEPTADA con id; 422 `referencia_repetida`/`datos_invalidos`; 503/429/500 → `PasarelaNoDisponibleException`; retardo 1,5 s > timeout 500 ms → `PasarelaNoDisponibleException`; servidor apagado → idem; GET `?referencia_cliente=RE7103` parsea estado y motivo; lista vacía → flujo vacío; estado desconocido → `PasarelaNoDisponibleException`.

**No verificado:** el Banco Cordillera real (no hay sandbox), la cuota de 5 req/s bajo carga real y el reintento contra un 422 `referencia_repetida` real tras un timeout (cubierto solo con el stub y el simulador).

`gradlew test` (20:38): **300 pruebas, 0 fallidas, 0 errores, 28 clases, BUILD SUCCESSFUL**.
