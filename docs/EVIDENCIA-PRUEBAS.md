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
