# Riesgos técnicos (de trabajo): servicio de reembolsos

Escala Baja / Media / Alta. El documentador la pasa a `RIESGOS.md` en la raíz con la matriz probabilidad × impacto.

| # | Riesgo | Prob. | Impacto | Mitigación en este corte | Mitigación siguiente | Responsable |
|---|---|---|---|---|---|---|
| R1 | **Doble pago** por reintentos, timeouts o 503 del banco (repite el incidente) | Baja | Alto | Referencia determinística (`RE<id>`) que el banco no acepta dos veces; el banco nunca se llama dentro de una transacción; 422 `referencia_repetida` se trata como enviado y se concilia (ADR-005, ADR-006) | Conciliación diaria contra el extracto del banco y alerta si hay más de una transferencia por referencia | Backend / Operaciones |
| R2 | **Identidad falsificable**: `X-Usuario` lo envía el cliente (autenticación simulada) | Alta | Alto | Autorización en el dominio y 404 al no dueño; desviación registrada (ADR-004) | JWT de un IdP o validado en el gateway; solo cambia `UsuarioHeaderMapper` | Seguridad |
| R3 | **Deducible aplicado de más** por facturas del mismo asegurado en paralelo | Baja | Alto | `FOR UPDATE` sobre el asegurado + `CHECK` en la BD + invariante del dominio (ADR-009) | Prueba de integración concurrente con BD real | Backend |
| R4 | **Backlog de pagos en diciembre**: 6 rad/s × 3 h ≈ 64.800 radicaciones contra un banco de 5 req/s (≥ 2 llamadas por pago) | Alta | Medio | Ritmo de ≤ 4 req/s, lote y pausa configurables; el estado `pago_en_proceso` es visible (ADR-005) | Priorizar los envíos sobre las conciliaciones, consultar con backoff y negociar la cuota con el banco | Backend / Negocio |
| R5 | **Varios pods** ejecutan el procesador y juntos superan 5 req/s (429) | Media | Medio | El 429 se trata como no disponible y se reintenta; el ritmo se configura por pod | Lock de líder o rate limiter compartido (Redis) | Backend |
| R6 | **Datos sensibles en claro en la BD** (diagnóstico, documento, cuenta) | Media | Alto | Enmascarado en las respuestas y `toString` enmascarado; logs sin estos datos (ADR-011) | Cifrado de columna (AES-GCM) con una llave en un gestor de secretos; auditoría de accesos | Seguridad |
| R7 | **Pruebas sin integración**: SQL, `FOR UPDATE`, constraints y Flyway no se prueban de forma automática | Media | Medio | Verificación manual con la app arriba y medición de carga (ADR-001) | Testcontainers MySQL para los adaptadores | QA / Backend |
| R8 | **Volumen**: 4,2 M filas + 1,6 M/año, con riesgo de consultas lentas | Media | Alto | Todas las consultas por PK o por índices UNIQUE e `(estado, id)`; ninguna función sobre columnas | Particionar o archivar el histórico; índice `(asegurado, fecha_radicacion)` para el listado (GUIA) | DBA |
| R9 | **Migración del histórico**: el 18 % de los CUFE está en mayúsculas y puede haber duplicados ocultos | Alta | Medio | Diseño con `CHECK(cufe = LOWER(cufe))` y `UNIQUE` | Script previo: `UPDATE … LOWER(cufe)` + reporte de duplicados para revisión manual antes de crear el UNIQUE | DBA |
| R10 | **Medición local no representativa** de producción | Alta | Medio | Medición a 6/s documentada con su entorno (ADR-019) | Prueba de carga en un ambiente con datos de 4,2 M | QA |
| R11 | **Agotamiento de conexiones** al escalar pods | Media | Alto | Pool de 10 por pod (ADR-020) | Alerta sobre `pool.espera_conexion` y un límite de pods documentado | Operaciones |
| R12 | **Dependencias** sin escaneo de vulnerabilidades | Media | Medio | Versiones gestionadas por el BOM de Boot; sin librerías extra | OWASP dependency-check en CI | Backend |
| R13 | **Secretos** con valor por defecto de desarrollo (`${DB_PASSWORD:app}`) | Media | Medio | Solo valores locales y documentados | Variables de entorno o un gestor de secretos en el despliegue | Operaciones |
| R14 | **Pago rechazado** (cuenta embargada, titular no coincide) y sin gestión | Media | Medio | Estado `pago_rechazado` con motivo visible para operaciones | Flujo para actualizar la cuenta y reintentar con una referencia nueva | Negocio |
| R15 | **Supuestos de negocio** (orden de reglas, renovación, CUFE de 16 caracteres) | Media | Medio | Registrados en ANALISIS §7 y DECISIONES | Validarlos con negocio | Producto |
