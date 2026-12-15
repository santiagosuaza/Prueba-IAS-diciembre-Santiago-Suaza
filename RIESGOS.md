# RIESGOS.md — Riesgos técnicos del servicio de reembolsos

Riesgos de **esta** solución, no genéricos. Escala: Baja / Media / Alta para la probabilidad y Bajo / Medio / Alto para el impacto. Las decisiones citadas (D-xx) están en [DECISIONES.md](DECISIONES.md).

## Matriz probabilidad × impacto

| Probabilidad \ Impacto | Bajo | Medio | Alto |
|---|---|---|---|
| **Alta** | | R4, R9, R10 | R2 |
| **Media** | | R5, R7, R12, R13, R14, R15, R16, R17 | R6, R8, R11 |
| **Baja** | | | R1, R3 |

**Prioridad de atención:**
1. **R2** (identidad falsificable): alta probabilidad y alto impacto; es lo primero antes de producción.
2. **R6, R8, R11** (datos en claro, volumen, conexiones): impacto alto.
3. **R4, R9, R10** (backlog de pagos, migración del histórico, medición local): muy probables; hay que resolverlos antes de diciembre.
4. **R1 y R3** son de impacto alto pero quedaron con probabilidad baja gracias al diseño; hay que vigilarlos para que no suban.

## Detalle

| # | Riesgo | Prob. | Impacto | Mitigación en este corte | Mitigación siguiente | Responsable (rol) |
|---|---|---|---|---|---|---|
| R1 | **Doble pago** por reintentos, timeouts o 503 del banco (repetir el incidente) | Baja | Alto | Referencia fija `RE<id>` que el banco no acepta dos veces; el banco nunca se llama dentro de una transacción; un 422 `referencia_repetida` se trata como enviado y se concilia (D-05, D-06). Probado en `ProcesarPagosPendientesUseCaseTest` y en el contrato. | Conciliación diaria contra el extracto del banco y alerta si hay más de una transferencia por referencia. | Desarrollador backend / Operaciones |
| R2 | **Identidad falsificable**: `X-Usuario` lo envía el cliente (autenticación simulada del enunciado) | Alta | Alto | Autorización en el dominio (`Usuario`) y 404 al no dueño; desviación registrada (D-04). | Identidad desde un gateway o un proveedor de identidad (JWT validado); solo cambia `UsuarioHeaderMapper`. | Seguridad |
| R3 | **Deducible aplicado de más** con facturas del mismo asegurado en paralelo | Baja | Alto | `SELECT … FOR UPDATE` sobre el asegurado + `CHECK` en la base + invariante del dominio (D-09). Probado a mano con dos radicaciones simultáneas de R-206. | Prueba automática de concurrencia con MySQL real (Testcontainers). | Desarrollador backend |
| R4 | **Backlog de pagos en diciembre**: 6 radicaciones/s × 3 h = 64.800 radicaciones; cada pago necesita al menos 2 llamadas (envío + conciliación) contra un banco de 5 peticiones/s | Alta | Medio | El pago va desacoplado del POST (D-05): la radicación no se frena. Ritmo, lote e intervalo configurables (`banco.pausa-entre-pagos`, `banco.lote`, `banco.intervalo`). El estado `pago_en_proceso` es visible. Con los valores actuales, un pod hace como máximo 20 llamadas por ciclo de ~18 s (20 × 0,4 s + 10 s), unas 1,1 por segundo. | Subir `banco.lote` para acercarse a 4 llamadas/s en total, priorizar envíos sobre conciliaciones, consultar con espera creciente y negociar la cuota con el banco. Alerta si un reembolso pasa más de 3 días hábiles en `pago_en_proceso`. | Desarrollador backend / Negocio |
| R5 | **Varios pods** ejecutan el procesador y juntos superan 5 peticiones/s (429) | Media | Medio | Un 429 se trata como "no disponible" y se reintenta con la misma referencia, sin riesgo de duplicar (D-23). El ritmo se configura por pod (S-16). | Un solo líder para el procesador o un limitador compartido entre pods. | Desarrollador backend |
| R6 | **Datos sensibles en claro en la base** (diagnóstico, documento, cuenta) | Media | Alto | Enmascarados en las respuestas, `toString` enmascarado y logs sin estos datos (D-11). Probado en `DatosSensiblesToStringTest` y `DetalleReembolsoRestMapperTest`. | Cifrado de columna (AES-GCM) con la llave en un gestor de secretos; auditoría de quién consulta el diagnóstico. | Seguridad |
| R7 | **Pruebas sin integración**: SQL, `FOR UPDATE`, restricciones y Flyway no se prueban de forma automática | Media | Medio | Verificación manual contra MySQL ([docs/EVIDENCIA-PRUEBAS.md](docs/EVIDENCIA-PRUEBAS.md)) y medición de carga (D-01). | Testcontainers con MySQL para los adaptadores R2DBC. | QA / Desarrollador backend |
| R8 | **Volumen**: 4,2 M filas + 1,6 M por año; una consulta mal escrita vuelve a recorrer toda la tabla | Media | Alto | Todas las consultas van por clave primaria o por índices (`uk_reembolso_cufe`, `uk_reembolso_idem`, `idx_reembolso_estado`); ninguna función sobre columnas (D-08, D-24). | Archivar o particionar el histórico; índice `(asegurado, id)` para la lista paginada ([GUIA-EXTENSION.md](GUIA-EXTENSION.md)). | DBA |
| R9 | **Migración del histórico**: el 18 % de los CUFE está en mayúsculas y puede haber facturas duplicadas ocultas | Alta | Medio | El esquema nuevo exige `CHECK (cufe = LOWER(cufe))` y `UNIQUE (cufe)` (D-08). | Script previo: `UPDATE … SET cufe = LOWER(cufe)` + reporte de duplicados para revisión manual antes de crear el `UNIQUE`. | DBA |
| R10 | **Medición local no representativa** de producción | Alta | Medio | Medición a 6/s documentada con su entorno y sus límites (ver abajo, D-19). | Prueba de carga en un ambiente con 4,2 M filas y varios pods. | QA |
| R11 | **Agotamiento de conexiones** al escalar pods (lo que pasó a las 10:15 del incidente) | Media | Alto | Pool de 10 por pod: 10 pods × 10 = 100 (D-20). | Alerta sobre la espera del pool y un máximo de pods documentado. | Operaciones |
| R12 | **Dependencias** sin escaneo de vulnerabilidades | Media | Medio | Versiones gestionadas por Spring Boot 4.2.0; sin librerías extra (solo springdoc con versión fija). | OWASP dependency-check en el pipeline. | Desarrollador backend |
| R13 | **Secretos** con valor por defecto de desarrollo (`DB_PASSWORD`, por defecto `app`, solo local) | Media | Medio | Credenciales leídas de variables de entorno; `.env` en `.gitignore`. | Variables de entorno o gestor de secretos en el despliegue; sin valor por defecto fuera de desarrollo. | Operaciones |
| R14 | **Pago rechazado** (cuenta embargada, titular no coincide) sin flujo de gestión | Media | Medio | Estado `pago_rechazado` con el motivo, visible para operaciones en el GET. | Flujo para corregir la cuenta y reintentar con una referencia nueva. | Negocio |
| R15 | **Supuestos de negocio** sin validar (orden de reglas, renovación, CUFE de 16 caracteres) | Media | Medio | Registrados con su efecto si son falsos (Supuestos S-01 a S-16 en [DECISIONES.md](DECISIONES.md)). | Validarlos con el área de negocio. | Producto |
| R16 | **Contrato del banco derivado del enunciado**, no publicado por el banco | Media | Medio | Prueba de contrato del consumo (`BancoCordilleraHttpAdapterContratoTest`); respuestas inesperadas se tratan como "no disponible", nunca como rechazo (D-23). | Contrato acordado con el banco y prueba en su ambiente de pruebas. | Desarrollador backend |
| R17 | **Lote ocupado por pagos viejos**: si 20 o más reembolsos antiguos siguen `en_proceso` en el banco (hasta 3 días hábiles), llenan cada lote ordenado por `id` y los nuevos esperan | Media | Medio | Lote configurable (`banco.lote`) (D-24). | Índice `(estado, actualizado_en, id)` y orden por última consulta, o separar envíos de conciliaciones. | Desarrollador backend |

## Medición del endpoint más exigido

El endpoint más exigido es `POST /reembolsos`: recibe el pico de diciembre (6 por segundo durante 3 horas) y es el que se cayó el 1 de octubre.

| Endpoint | Carga | Respuestas | p50 | p95 | p99 | Máx. | Objetivo (§6) | Resultado |
|---|---|---|---|---|---|---|---|---|
| `POST /reembolsos` | 6/s durante 60 s (360 peticiones) | 360 × 201, 0 errores | 30 ms | **68 ms** | 834 ms | 1.325 ms | p95 ≤ 3.000 ms | Cumple |
| `GET /reembolsos/RE-7109` | 20/s durante 30 s (600 peticiones) | 600 × 200, 0 errores | 14 ms | **28 ms** | 71 ms | 266 ms | p95 ≤ 300 ms | Cumple |

- **Comando:** con la app arriba, desde `prueba/`: `.\gradlew.bat -q medirRadicacion --args="http://localhost:8090"`.
- **Entorno:** un equipo de desarrollo (Windows 11, Java 21), MySQL 8.4 en Docker, pool de 10 conexiones, un solo proceso de la app, cliente y servidor en la misma máquina. El procesador de pagos simulado corrió durante la medición y compitió por el pool y por los bloqueos.
- **Lectura:** los dos objetivos se cumplen con margen amplio. La cola del POST (p99 834 ms) viene del arranque en frío y del `FOR UPDATE` por asegurado: con 6 asegurados rotando, las radicaciones de un mismo asegurado esperan su turno.
- **Límites (riesgo R10):** un pod, 60 s y una base pequeña; no reproduce 4,2 M filas ni 10 pods contra el límite de 100 conexiones.
- **Salida completa:** [docs/evidencia/medicion-radicacion.txt](docs/evidencia/medicion-radicacion.txt).
