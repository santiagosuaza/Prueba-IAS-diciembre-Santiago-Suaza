# Matriz de riesgos técnicos del corte (CRED-201)

Riesgos de **esta** solución: API de radicación y consulta con Spring WebFlux, R2DBC y MySQL, y token JWT emitido localmente. Escala: Baja / Media / Alta.

## Matriz probabilidad × impacto

| Probabilidad \ Impacto | **Bajo** | **Medio** | **Alto** |
|---|---|---|---|
| **Alta** | — | R8 · R16 | — |
| **Media** | R4 · R15 | R5 · R12 | R2 · R3 · R9 · R14 · R18 |
| **Baja** | R11 | R1 · R10 · R13 · R17 | R6 · R7 |

Prioridad de atención: la columna **Alto** con probabilidad Media (R2, R3, R9, R14, R18), y después R8 y R16.

## Detalle

| # | Riesgo | Prob. | Impacto | Mitigación en este corte | Mitigación siguiente | Responsable (rol) |
|---|---|---|---|---|---|---|
| R2 | Autenticación simplificada: JWT HS256 emitido con una herramienta local, sin proveedor de identidad | Media | Alto | Secreto solo por la variable `JWT_SECRET`; se validan firma, expiración, `agencia` y `rol` | IdP corporativo con RS256/JWKS y rotación de llaves | Líder técnico |
| R3 | Que alguien reintroduzca una caché del GET sin la agencia en la llave, sin límite o con datos personales (repetir el 1 de diciembre) | Media | Alto | No hay caché (ADR-008); filtro por agencia en la consulta y en el dominio | Ruta segura del `POSTMORTEM.md` §7 y prueba de acceso cruzado como compuerta del despliegue | Líder técnico |
| R9 | Datos personales en logs | Media | Alto | Los logs llevan solo campo, código o id; nunca el cuerpo ni el documento | Enmascarado en el appender y auditoría de logs | Desarrollador · oficial de protección de datos |
| R14 | Quien tenga el secreto HS256 puede emitir tokens de cualquier agencia. `application.yml` trae un secreto por defecto conocido, solo para desarrollo (ADR-006, decisión de Santiago): si la app arranca sin `JWT_SECRET`, cualquiera con el repositorio puede fabricar tokens sin pasar por `/auth/login` | Media | Alto | `JWT_SECRET` real fuera del repositorio (`.env` ignorado, `.env.example` sin valor real); el comentario del yml y el README exigen definirlo en todo despliegue | Quitar el valor por defecto o moverlo a un perfil `local`; verificación en el pipeline de que `JWT_SECRET` está definido; RS256 con la llave privada solo en el IdP | SRE · seguridad |
| R18 | Fuerza bruta contra `POST /auth/login`: no hay bloqueo por intentos ni límite de peticiones (ADR-018) | Media | Alto | BCrypt de coste 10 (unos 100 ms por intento); 401 genérico igual para usuario inexistente o clave errada; log WARN con el usuario | Límite de peticiones por IP y por usuario (por ejemplo, con Redis); bloqueo temporal tras N fallos; IdP corporativo en producción | Líder técnico · seguridad |
| R8 | Ids secuenciales y adivinables (`SOL-26-NNNNNN`) que permiten probar ids | Alta | Medio | El aislamiento no depende de ocultar el id: ajeno e inexistente dan el mismo 404 | Límite de peticiones por analista y alerta de muchos 404 seguidos | SRE |
| R16 | Sin pantalla (CRED-202 recortada): no hay evidencia de WCAG 2.2 AA, LCP ni limpieza del equipo compartido | Alta | Medio | Declarado en ADR; propuesta de pantalla documentada | Construir CRED-202 con revisión axe en CI | Líder técnico |
| R5 | Pruebas solo unitarias: no detectan errores de SQL, de migraciones ni de la cadena de seguridad real | Media | Medio | Flyway valida al arrancar; verificación manual con curl de 201/400/401/403/404/422 | Pruebas de integración con MySQL `app_test` | Desarrollador |
| R12 | Errores de fecha por zona horaria (radicación cerca de la medianoche, vencimiento y estado) | Media | Medio | `Clock` de America/Bogota inyectado; `vence` como fecha de Bogotá; estado calculado al leer | — | Desarrollador |
| R4 | Crecimiento de la tabla `solicitud` (~2.600 al día, ~950.000 al año) | Media | Bajo | Solo lecturas por clave primaria e índice | Particionar o archivar por año | DBA |
| R15 | El correo se devuelve sin enmascarar en la consulta | Media | Bajo | Literal del contrato; solo lo ve la agencia dueña | Enmascararlo si lo pide el oficial de datos | Oficial de protección de datos |
| R1 | Dos agencias dan de alta al mismo asociado a la vez | Baja | Medio | Índice único `(tipo_documento, documento)` → 409; radicación en una sola transacción | Reintento acotado ante 409 | Desarrollador |
| R10 | En el pico de 8 rps, el p95 del POST supera 300 ms | Baja | Medio | Pocas sentencias cortas por clave; nada bloqueante; medición con `carga/radicar-8rps.mjs` | Métricas p95 en producción y pool R2DBC dimensionado | SRE |
| R13 | El redondeo difiere de la regla oficial de la cooperativa | Baja | Medio | `HALF_UP` por componente, fijado con el ejemplo del Anexo C | Validar con el área financiera | Líder técnico |
| R17 | Dependencias con vulnerabilidades no escaneadas | Baja | Medio | Versiones del BOM de Spring Boot | OWASP dependency-check en CI | SRE |
| R6 | Una llamada bloqueante oculta en la cadena reactiva | Baja | Alto | Revisión con grep de `block`/`subscribe(` | BlockHound en las pruebas | Desarrollador |
| R7 | Fuga entre agencias en la consulta (BOLA) | Baja | Alto | `WHERE id AND agencia`, verificación en el dominio, 404 idéntico y prueba del escenario 4 | Prueba de acceso cruzado en CI | Desarrollador |
| R11 | Dos radicaciones casi simultáneas del mismo asociado: gana la última actualización de sus datos laborales | Baja | Bajo | Cada solicitud guarda su propia foto de la oferta | `@Version` en `asociado` si el negocio lo exige | Desarrollador |
