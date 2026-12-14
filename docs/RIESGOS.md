# Riesgos técnicos

> Reto DD-FS-20261211-libz. Alimenta `MATRIZ-RIESGOS.md` (CRED-203, T-07), que agrega el responsable por rol.

| # | Riesgo | Prob. | Impacto | Mitigación aplicada | Mitigación futura |
|---|---|---|---|---|---|
| R1 | Carrera al dar de alta el mismo asociado desde dos agencias a la vez | Baja | Medio | `UNIQUE (tipo_documento, documento)` → `DuplicateKeyException` → 409; transacción única en `RadicarSolicitudUseCase` | Reintento acotado del caso de uso ante 409 |
| R2 | Autenticación simplificada: JWT HS256 emitido por una herramienta local, sin IdP (ADR-006) | Media | Alto | Secreto por `JWT_SECRET` (≥ 32 bytes), expiración de 8 h, validación de `agencia` y `rol` | IdP corporativo con RS256/JWKS y rotación de llaves |
| R3 | Que alguien reintroduzca una caché del GET sin la agencia en la llave, sin límite o con datos personales (repetir el 1 de diciembre) | Media | Alto | Sin caché (ADR-008); filtro por agencia en la consulta y en el dominio (ADR-007) | Ruta segura del POSTMORTEM + prueba de acceso cruzado como compuerta del despliegue |
| R4 | Crecimiento de `solicitud` (unas 2.600 por día, unas 950.000 al año) | Media | Bajo | Solo lecturas por PK; índice en `asociado_id` | Particionar o archivar por año; listados paginados si se piden |
| R5 | Pruebas solo unitarias (ADR-001): no detectan errores de SQL o migraciones R2DBC ni de la cadena de seguridad real | Media | Medio | `bindToController` (JSON, 400, ProblemDetail); curl manual de 401/403/404; Flyway valida al arrancar | `@SpringBootTest` + MySQL `app_test` y prueba de la cadena con `WebFilterChainProxy` |
| R6 | Llamada bloqueante oculta en la cadena reactiva | Baja | Alto | Criterios §2 + grep del revisor (`block\|subscribe(`) | BlockHound en pruebas |
| R7 | Fuga entre agencias (BOLA) en la consulta | Baja | Alto | `WHERE id AND agencia` + `esVisiblePara` + 404 idéntico; prueba del Gherkin 4 | Prueba automatizada de acceso cruzado en CI |
| R8 | Ids secuenciales y adivinables (`SOL-26-NNNNNN`) que permiten enumerar | Alta | Medio | El aislamiento no depende de ocultar el id (R7); no hay diferencia entre ajeno e inexistente | Rate limiting por analista y alerta de muchos 404 seguidos |
| R9 | Datos personales en logs (el log del 1 de diciembre traía el documento completo) | Media | Alto | Logs solo con id, agencia y analista; nunca el body; revisión con grep | Filtro de enmascarado en el appender y auditoría de logs |
| R10 | Pico de 8 rps con p95 > 300 ms (consecutivos y transacción) | Baja | Medio | 4 sentencias cortas por PK o único; medición con script Node (T-08) | Pool R2DBC dimensionado, métricas p95 en Actuator/Prometheus |
| R11 | *Last write wins* al actualizar los datos laborales del asociado en dos radicaciones casi simultáneas | Baja | Bajo | Cada solicitud guarda su propia foto de la oferta (ADR-011) | `@Version` en `asociado` si el negocio exige detectarlo |
| R12 | Errores de fecha por zona horaria (radicación cerca de la medianoche, vence/estado) | Media | Medio | `Clock` de Bogotá inyectado; `vence` en `LocalDate` de Bogotá; pruebas de borde (23:30 Bogotá) | — |
| R13 | Diferencia de redondeo respecto a la regla oficial de la cooperativa | Baja | Medio | `HALF_UP` por componente, fijado con el ejemplo del Anexo C (ADR-009) | Validar con el área financiera |
| R14 | Secreto HS256 compartido: quien lo tenga emite tokens de cualquier agencia | Media | Alto | Fuera del repositorio (`.env` en `.gitignore`, `.env.example` sin valor) | RS256 con la llave privada solo en el IdP |
| R15 | El correo se devuelve sin enmascarar en la consulta (S-13) | Media | Bajo | Literal del contrato; solo lo ve la agencia dueña | Enmascarar el correo si el oficial de datos lo pide |
| R16 | Sin pantalla: no hay evidencia de WCAG 2.2 AA, de LCP ni de la limpieza del equipo compartido | Alta (si se recorta) | Medio | ADR-013 y ADR-014 lo declaran | Implementar CRED-202 con axe en CI |
| R17 | Dependencias con vulnerabilidades no escaneadas | Baja | Medio | Versiones del BOM de Spring Boot | OWASP dependency-check en CI |
