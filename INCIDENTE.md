# INCIDENTE.md — Caída de la radicación de reembolsos del 1 de octubre de 2026

Postmortem sin culpables. Las personas actuaron con la información que tenían en ese momento. El análisis se centra en el sistema, no en quién tomó cada decisión.

Fuente de los registros: `docs/ENUNCIADO.md` §4.1 ("Registros y métricas del componente actual el jueves 2026-10-01"). Todas las horas son de Bogotá.

## 1. Resumen

| Aspecto | Dato |
|---|---|
| Qué pasó | La radicación de reembolsos (v1.9.4) se degradó desde las 09:00 y se desactivó a las 14:30. |
| Impacto en usuarios | Errores de hasta el 24,6 % (12:00) y p95 de hasta 12,4 s, frente a un objetivo de 3 s. |
| Impacto financiero | **37 reembolsos pagados dos veces** (conciliación del 2 de octubre, 08:10). Además, 31 transferencias quedaron creadas aunque el banco respondió 503 o no respondió (08:12). |
| Severidad | Alta: indisponibilidad de 4,5 h (10:00 a 14:30) y pérdida de dinero difícil de recuperar. |
| Capas | Persistencia (C1), integración (C2) y configuración (C3). Ver sección 3. |
| Detección → mitigación | Métricas de las 09:00 → índice (10:40, sin efecto), escalado de pods (10:15) y de base (13:00), desactivación de la radicación (14:30). Los pagos dobles se detectaron al día siguiente en la conciliación (08:10). |
| Detonante | Correo a 310.000 asegurados (08:30) y la app 5.2, que envía facturas en paralelo (09:30). |
| Causa raíz | Dos defectos independientes: (1) **persistencia**: la búsqueda de factura repetida no puede usar índice y lee 4,18 M filas en cada radicación; (2) **integración**: la transferencia se envía dentro de una transacción que puede revertirse, con una Idempotency-Key nueva en cada intento. Un tercer factor agravó la caída: el pool de conexiones superó el límite de la base al escalar. |

## 2. Línea de tiempo con evidencia

| Hora | Registro (cita del log) | Qué demuestra |
|---|---|---|
| 07:00:02 | `4 pods, pool de 15 conexiones por pod; base de 8 vCPU que admite 100 conexiones` | 4 × 15 = 60 de 100 conexiones: hay margen, pero poco. |
| 07:00:03 | `busca la factura repetida, valida plazo y cobertura, liquida, guarda, envía la transferencia al banco y confirma` | El envío al banco ocurre **antes** del commit. |
| 07:00:03 | `la Idempotency-Key hacia el banco se genera en cada intento de envío` | La clave hacia el banco no es estable: el banco no puede detectar el duplicado. |
| 08:00:05 | `radicaciones_s=0.5` … `db.cpu=22%` … `db.lecturas_logicas_s=2.1M` | 2,1 M ÷ 0,5 ≈ 4,2 M filas leídas por radicación **antes** del pico. El defecto ya existía. |
| 08:30:00 | `envía el correo «radica tus facturas pendientes» a 310.000 asegurados` | Detonante del tráfico. |
| 09:00:05 | `radicaciones_s=1.6` … `db.cpu=71%` … `db.lecturas_logicas_s=6.8M` | Las lecturas crecen en proporción a las radicaciones (6,8 M ÷ 1,6 ≈ 4,25 M): un recorrido completo por petición. |
| 09:12:40 | `consulta lenta 1840 ms: factura repetida WHERE LOWER(cufe) = LOWER(:cufe) filas_leidas=4180212` | La consulta culpable y su costo. |
| 09:30:00 | `la app publica la versión 5.2: envía en paralelo las facturas…` | Más concurrencia, también sobre el mismo asegurado. |
| 10:00:05 | `db.cpu=99% db.cola_cpu=31` … `pool.espera_conexion_p95_ms=2600`, `errores=7.8%` | La base está saturada de CPU. |
| 10:06:31 | `consulta cancelada a los 10000 ms (factura repetida); transacción revertida` | Las peticiones empiezan a agotar el tiempo en la misma consulta. |
| 10:15:00 | `escala el servicio de 4 a 10 pods` | Mitigación sobre la capa equivocada. |
| 10:40:12 | `dba crea el índice idx_reembolso_cufe sobre reembolsos(cufe)` | Índice sobre la columna, pero la consulta aplica `LOWER()` a la columna. |
| 11:00:05 | `pods=10 cpu_pod=9% heap=47% db.cpu=100%` … `db.conexiones=100/100 conexiones_rechazadas=2210` | La app está ociosa; 10 × 15 = 150 conexiones posibles contra un límite de 100. |
| 11:05:47 | `consulta lenta 2950 ms … filas_leidas=4183390 plan=TABLE ACCESS FULL` | **Después** del índice, el plan sigue siendo un recorrido completo. |
| 11:42:18 | `consulta cancelada a los 10000 ms después de enviar la transferencia al banco; transacción revertida` | Mecanismo exacto del doble pago: el dinero salió y el registro no quedó. |
| 11:42:25 | `la app reintenta la radicación de R-90127 (mismo Idempotency-Key)` | La app hizo lo correcto. El servicio no tenía nada guardado y generó otra clave para el banco. |
| 12:00:05 / 14:00:05 | `banco.p50_ms=710` … `banco.errores=2.0% banco.429=0.0%` / `banco.p50_ms=700` … `banco.errores=2.1% banco.429=0.0%` | El banco se comportó como siempre (p50 690 ms a las 08:00). |
| 12:30:05 | `liquidacion.p95_ms=6 deducible.filas_leidas_p95=1` | El cálculo y la lectura del deducible no son el problema. |
| 13:00 / 13:30 | `base escalada a 16 vCPU`; `db.cpu=96%` y luego `db.cpu=100%` | Escalar la base solo alivió unos minutos. |
| 14:30:00 | `operación desactiva la radicación en la app` | Mitigación final del día. |
| 15:00:05 / 16:20:44 | `radicaciones_s=0.1` … `db.cpu=7%`; `consulta lenta 1210 ms … filas_leidas=4186004` | Aun sin carga, la consulta tarda más de 1 s y lee 4,18 M filas. |
| 10-02 07:00 | `la app envía 9.412 radicaciones pendientes (mismo Idempotency-Key)` | El backlog vuelve con la misma clave de la app. |
| 10-02 08:10 | `37 reembolsos con dos transferencias exitosas` … `el reintento la envió de nuevo con otra Idempotency-Key` | Confirma el mecanismo del doble pago. |
| 10-02 08:12 | `el banco respondió 503 o no respondió a 212 envíos; 31 de esas transferencias sí quedaron creadas` | Riesgo oculto: un "fallido" puede haber pagado. Solo se sabe consultando por referencia. |
| 10-02 09:30 | `crece cerca de 1,6 millones de filas por año; el 18 % de los CUFE está guardado en mayúsculas` | Explica por qué se usó `LOWER()`, y que el problema crece con el tiempo. |

## 3. Causa raíz y capa

| # | Causa | Capa | Evidencia |
|---|---|---|---|
| C1 | La búsqueda de factura repetida aplica una función sobre la columna (`WHERE LOWER(cufe) = LOWER(:cufe)`). La base no puede usar el índice y recorre toda la tabla (`TABLE ACCESS FULL`, 4,18 M filas) en **cada** radicación. El índice `idx_reembolso_cufe(cufe)` de las 10:40 no sirve porque indexa `cufe`, no `LOWER(cufe)`. El origen es que el CUFE no se normaliza al guardar (18 % en mayúsculas). | Persistencia (modelo de datos y consulta) | 09:12:40, 11:05:47, 16:20:44; lecturas lógicas proporcionales a las radicaciones (08:00, 09:00); 10-02 09:30. |
| C2 | La transferencia se envía **dentro** de la transacción, antes del commit, con una Idempotency-Key **nueva en cada intento**. Si la transacción se revierte después de enviar, el reembolso no queda registrado; el reintento de la app vuelve a radicar y envía otra transferencia con otra clave, y el banco no la reconoce como repetida. Resultado: 37 pagos dobles. | Integración (orden de efectos y idempotencia) | 07:00:03 (dos líneas), 11:42:18, 11:42:25, 10-02 08:10. |
| C3 (agravante) | Pool de 15 conexiones por pod sin relación con el límite de la base: al escalar a 10 pods, 10 × 15 = 150 > 100. Se rechazaron 2.210 conexiones. | Configuración / operación | 07:00:02, 10:15:00, 11:00:05. |

C1 explica la caída. C2 explica el dinero perdido y existe aunque la base esté sana: solo necesita que una transacción se revierta después del envío. C3 convirtió la mitigación de las 10:15 en más errores.

## 4. Hipótesis descartadas

| Hipótesis | Evidencia que la descarta |
|---|---|
| Falta CPU en los pods | `cpu_pod=9%` a las 11:00 con 10 pods y la base al 100 %. |
| Memoria, heap o GC de la app | `heap=47%` (11:00), `gc pausa=160ms heap=51%` (11:31), `gc pausa=150ms heap=49%` (13:45). Pausas cortas frente a p95 de 8 a 12 s. |
| El banco lento o limitando (429) | `banco.p50_ms=710`/`700`, `banco.errores=2.0%`/`2.1%`, `banco.429=0.0%` a las 12:00 y 14:00. Es su comportamiento normal (690 ms y 1,9 % a las 08:00). |
| La liquidación o la lectura del deducible | `liquidacion.p95_ms=6 deducible.filas_leidas_p95=1` (12:30). |
| Faltan pods | Pasar de 4 a 10 pods (10:15) empeoró: errores del 7,8 % al 21,3 %, `db.conexiones=100/100`, 2.210 rechazadas (11:00). |
| Faltan vCPU en la base | Con 16 vCPU (13:00) la CPU bajó a 96 % y volvió a 100 % a las 13:30. |
| Falta un índice | El índice se creó a las 10:40 y a las 11:05 el plan seguía en `TABLE ACCESS FULL`. |
| La app 5.2 es la causa | Amplificó la carga, pero el recorrido de ~4,2 M filas por radicación ya ocurría a las 08:00, antes de la versión 5.2 (09:30) y del correo (08:30). |


## 5. Cómo lo previene este servicio

Las rutas de código son relativas a `prueba/src/main/java/com/ias/prueba/` salvo que se indique otra cosa. Cada decisión está registrada en [DECISIONES.md](DECISIONES.md).

| Causa | Prevención | Dónde está (código) | Prueba que lo demuestra |
|---|---|---|---|
| C1 | El CUFE se normaliza a minúsculas en el dominio, antes de llegar a la base. | `domain/model/reembolso/Cufe.java` (`toLowerCase(Locale.ROOT)` en el constructor); D-08 | `CufeTest.dadoElCufeDeRe7103EnMayusculas_cuandoSeCompara_entoncesEsIgualAlMinusculo` |
| C1 | La columna `cufe` es `CHARACTER SET ascii COLLATE ascii_bin`, con `CHECK (cufe = LOWER(cufe))` y `UNIQUE (cufe)`. La base rechaza un CUFE en mayúsculas y un duplicado, aun en una carrera. | `prueba/src/main/resources/db/migration/V1__crear_tablas.sql` (`ck_reembolso_cufe`, `uk_reembolso_cufe`); D-08 | Manual: `INSERT` con `B7E05C19D4A28F60` → `ERROR 3819 … 'ck_reembolso_cufe' is violated` ([docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md), lote T-01 a T-03) |
| C1 | La búsqueda de factura repetida es por **igualdad**, sin `LOWER()` sobre la columna, y usa el índice único. | `infrastructure/drivenadapters/r2dbc/reembolso/ReembolsoR2dbcRepository.java` (`findByCufe`), llamado desde `RadicarReembolsoUseCase.radicarFacturaNueva` | `RadicarReembolsoUseCaseTest.dadoCufeYaRadicado_cuandoSeRadica_entoncesFacturaRepetidaConElReembolsoExistente`. Manual: el CUFE de RE-7103 en mayúsculas → `409 FACTURA_REPETIDA` con `reembolso_existente: "RE-7103"` y sin fila nueva |
| C1 | Si dos radicaciones del mismo CUFE llegan a la vez, la segunda choca con `uk_reembolso_cufe` y se responde como factura repetida, no como error 500. | `ReembolsoPersistenceAdapter.guardar` (`onErrorResume(DuplicateKeyException…)`) | `ReembolsoPersistenceAdapterTest.dadoDuplicateKeyYCufeExistente_cuandoSeGuarda_entoncesFacturaRepetidaConElExistente` |
| C2 | **El POST no llama al banco.** Decide, liquida y guarda en `pago_en_proceso` en una transacción corta. Un procesador programado paga **después**, fuera de toda transacción: la tabla `reembolso` actúa como bandeja de salida. Ningún efecto externo ocurre dentro de una transacción que se pueda revertir. | `RadicarReembolsoUseCase` (no depende del banco); `application/usecase/pago/ProcesarPagosPendientesUseCase.java` (sin `@Transactional`, a propósito); `infrastructure/entrypoints/scheduler/ProcesadorPagosScheduler.java` (cada `banco.intervalo` = 10 s); D-05 | `ProcesarPagosPendientesUseCaseTest` (12 pruebas). Medición: 360 radicaciones con 0 errores mientras el procesador pagaba |
| C2 | `referencia_cliente` **fija** por reembolso (`"RE" + id`, p. ej. `RE7103`), enviada también como `Idempotency-Key` al banco. El banco rechaza una referencia repetida de cualquier fecha, no solo durante 24 h. Un 422 `referencia_repetida` se trata como "ya enviado" y se concilia. Un 503, un 429 o un timeout dejan el reembolso igual y el siguiente ciclo reintenta **con la misma referencia**. | `Reembolso.referenciaCliente()`; `infrastructure/drivenadapters/bancocordillera/BancoCordilleraHttpAdapter.enviar` (`.header("Idempotency-Key", transferencia.referenciaCliente())`); D-06 | `ProcesarPagosPendientesUseCaseTest.dadoRe7103_cuandoSeEnviaDosVeces_entoncesLaReferenciaEsRE7103EnAmbosIntentos`, `…dadoReferenciaRepetida_cuandoSeProcesa_entoncesQuedaEnviadoSinIdYEnPagoEnProceso`, `…dadoBancoNoDisponible_cuandoSeProcesa_entoncesNoGuardaYCompletaSinError`. Contrato: `BancoCordilleraHttpAdapterContratoTest.dadoUnaTransferencia_cuandoSeEnvia_entoncesHacePostConIdempotencyKeyYCincoCamposSnakeCase` |
| C2 | Conciliación con `GET /pagos/v2/transferencias?referencia_cliente=…`: `exitosa` → `pagado`; `rechazada` → `pago_rechazado` con su motivo; `en_proceso` o lista vacía → se vuelve a consultar en el siguiente ciclo. Así se descubren casos como las "31 creadas pese al 503". | `ProcesarPagosPendientesUseCase.conciliar`; `BancoCordilleraHttpAdapter.consultar`; D-05, D-23 | `ProcesarPagosPendientesUseCaseTest.dadoEnviadoYBancoReportaExitosa_cuandoSeConcilia_entoncesPagadoSinReenviar`, `…dadoEnviadoYBancoReportaRechazadaPorEmbargo…`, `…dadoEnviadoYBancoSinTransferencias…`. Contrato: `…dadoUnaListaDelGet_cuandoSeConsulta_entoncesGetConReferenciaYParseaEstadoYMotivo` |
| C2 | La `Idempotency-Key` de la app se guarda en la fila del reembolso, con `UNIQUE (asegurado, idempotency_key)` y sin vencimiento (la app reenvía hasta 7 días). Un reenvío devuelve el reembolso existente con 200, sin crear otro ni volver a aplicar el deducible. La misma clave con otra factura da 409. | `RadicarReembolsoUseCase.radicarUnaVez`; `Reembolso.confirmarReenvio`; `uk_reembolso_idem` en `V1__crear_tablas.sql`; D-07 | `RadicarReembolsoUseCaseTest.dadoMismaClaveYMismoCufe_cuandoSeReenvia_entoncesDevuelveElExistenteNoNuevoSinGuardar`, `…dadoMismaClaveConOtroCufe_cuandoSeReenvia_entoncesConflictoIdempotencyKeyReutilizada`; `ReembolsoControllerTest.dadoReenvioConMismaClave_cuandoSeRadica_entonces200SinLocation`. Manual: reenvío de RE-7109 → 200 con el mismo cuerpo |
| C2 (paralelo de la app 5.2) | El saldo del deducible se lee con `SELECT … FOR UPDATE` sobre el asegurado, dentro de la transacción corta de la radicación (y de la revisión). Dos facturas del mismo asegurado en paralelo se atienden una después de la otra. Respaldo en la base: `ck_asegurado_deducible` impide superar el deducible anual. | `infrastructure/drivenadapters/r2dbc/asegurado/AseguradoR2dbcRepository.java` (`SELECT * FROM asegurado WHERE asegurado = :codigo FOR UPDATE`); `@Transactional` en `RadicarReembolsoUseCase.ejecutar` y en `ResolverRevisionUseCase`; D-09 | `AseguradoTest.dadoUnSaldoDeDeducible_cuandoSeLiquida_entoncesElConsumidoNuncaSuperaElAnual`. Manual: dos radicaciones simultáneas de R-206 con saldo 50.000 → una aplica 50.000 y la otra 0; consumido final 200.000 = anual ([docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md), caso 24) |
| C3 | Pool de 10 conexiones por pod: 10 pods × 10 = 100, el límite de la base. | `prueba/src/main/resources/application.yml` (`spring.r2dbc.pool.max-size: 10`); D-20 | Configuración. No hay prueba automática con varios pods (riesgo R11 en [RIESGOS.md](RIESGOS.md)) |
| Banco limitado a 5 req/s | El procesador envía un pago a la vez con 400 ms de pausa entre pagos. Un 429 se trata como "no disponible" y se reintenta en el siguiente ciclo. | `application.yml` (`banco.pausa-entre-pagos: 400ms`, `banco.lote: 20`); `ProcesarPagosPendientesUseCase.ejecutar` (`delayElements` + `concatMap`) | `BancoCordilleraHttpAdapterContratoTest.dadoUnBancoQueRespondeErrorTransitorio_cuandoSeEnvia_entoncesPasarelaNoDisponible` |

### Medición del endpoint más exigido

`POST /reembolsos` a 6 radicaciones por segundo durante 60 s (el pico de diciembre), con el procesador de pagos corriendo al mismo tiempo: **p95 68 ms, 360 de 360 respuestas 201, 0 errores**. `GET /reembolsos/{reembolso}` a 20/s: **p95 28 ms**. Los objetivos son 3 s y 300 ms. Detalle, entorno y límites en [docs/evidencia/medicion-radicacion.txt](docs/evidencia/medicion-radicacion.txt). Se midió en un equipo local con una base pequeña, no con 4,2 M filas (riesgo R10 en [RIESGOS.md](RIESGOS.md)).

## 6. Acciones para que no se repita

| Acción | Tipo | Por qué | Responsable (rol) | Estado |
|---|---|---|---|---|
| Normalizar el CUFE, `UNIQUE (cufe)` y búsqueda por igualdad. | Preventiva | C1 | Desarrollador | En el código (sección 5) |
| Pago fuera de la transacción, referencia fija y conciliación. | Preventiva | C2 | Desarrollador | En el código (sección 5) |
| Migrar el histórico: `UPDATE reembolso SET cufe = LOWER(cufe)` después de revisar los duplicados que aparezcan, y solo entonces crear el `UNIQUE`. | Preventiva | El 18 % de los CUFE está en mayúsculas (10-02 09:30). El `UNIQUE` fallaría si hay facturas repetidas. Ver riesgo R9. | DBA + desarrollador | Pendiente (fuera del código) |
| Conciliar por referencia los 212 envíos con 503 o sin respuesta del 1 de octubre y gestionar la recuperación de los 37 pagos dobles. | Correctiva | 31 transferencias sí quedaron creadas (10-02 08:12). | Operaciones | Pendiente |
| Fijar el número máximo de pods a partir del pool (pods × pool ≤ 100) y alertar sobre la espera de conexiones del pool. | Detección | Evita repetir la mitigación de las 10:15. | Operaciones | Pendiente |
| Alerta diaria: más de una transferencia exitosa por `referencia_cliente`. | Detección | Detecta un doble pago el mismo día. | Operaciones | Pendiente |
| En la revisión de código, rechazar cualquier llamada externa dentro de un método `@Transactional`. | Proceso | Es el patrón que causó C2. | Líder técnico | Pendiente |
| Repetir la medición con 4,2 M filas y varios pods antes de diciembre. | Detección | La medición actual es local (riesgo R10). | QA | Pendiente |
