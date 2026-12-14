# Índice de decisiones (ADR)

El registro oficial está en [`docs/adr/`](adr/): un archivo por decisión con la plantilla del Anexo F (ADR-004).

| ADR | Decisión | Etiquetas |
|---|---|---|
| [001](adr/ADR-001-pruebas-unitarias-por-capa-sin-contexto-spring.md) | Pruebas unitarias por capa, sin levantar Spring ni la BD | pruebas |
| [002](adr/ADR-002-criterios-de-revision-y-mappers-manuales.md) | Criterios de revisión obligatorios y mappers manuales | arquitectura · operación |
| [003](adr/ADR-003-stack-java-webflux-r2dbc-mysql.md) | Java 21, WebFlux, R2DBC, MySQL 8.4; Flyway por JDBC | stack · rendimiento |
| [004](adr/ADR-004-registro-oficial-de-decisiones-en-docs-adr.md) | `docs/adr/` es el registro oficial | operación · alcance |
| [005](adr/ADR-005-pagadoras-y-parametros-en-configuracion.md) | Pagadoras y parámetros en `application.yml`, no en tablas | datos · alcance |
| [006](adr/ADR-006-jwt-hs256-local-sin-endpoint-de-login.md) | JWT HS256 local, sin endpoint de login | seguridad |
| [007](adr/ADR-007-aislamiento-por-agencia-en-consulta-y-dominio.md) | Aislamiento por agencia en la consulta y en el dominio; 404 idéntico | seguridad · datos |
| [008](adr/ADR-008-sin-cache-en-la-consulta.md) | Sin caché ni Redis en la consulta | rendimiento · seguridad · alcance |
| [009](adr/ADR-009-bigdecimal-y-redondeo-half-up-por-componente.md) | `BigDecimal`, `HALF_UP` por componente, límite exacto | datos |
| [010](adr/ADR-010-ids-de-negocio-con-consecutivos-auto-increment.md) | Ids de negocio con consecutivos `AUTO_INCREMENT` | datos |
| [011](adr/ADR-011-foto-de-la-oferta-y-estado-calculado-al-leer.md) | Foto de la oferta; estado calculado al leer | datos |
| [012](adr/ADR-012-supuestos-ante-ambiguedades.md) | Supuestos ante ambigüedades | alcance |
| [013](adr/ADR-013-lo-que-se-decide-no-hacer.md) | Lo que no se hace (incluida la pantalla CRED-202) | alcance |
| [014](adr/ADR-014-verificacion-que-se-probo-y-que-no.md) | Verificación: qué se probó y qué no | pruebas · rendimiento |
| [015](adr/ADR-015-seguros-como-strategy.md) | Seguros como Strategy (`ReglaSeguro`) | arquitectura |
| [016](adr/ADR-016-contrato-snake-case-y-rangos-en-el-dominio.md) | Contrato snake_case por DTO; rangos en el dominio | arquitectura |
| [017](adr/ADR-017-paquetes-por-agregado.md) | Paquetes por agregado en cada capa; puertos en `gateways/` | arquitectura |
| [018](adr/ADR-018-endpoint-de-login.md) | `POST /auth/login` con usuarios de demo en configuración (BCrypt); desviación consciente del alcance | seguridad · alcance |

## Problemas encontrados durante el desarrollo

| Síntoma | Causa raíz | Solución | Prueba o evidencia |
|---|---|---|---|
| La respuesta traía `total_apagar` | `SnakeCaseStrategy` separa `totalAPagar` como `total_a_pagar` → `total_apagar` | `@JsonProperty("total_a_pagar")` en los DTO de salida | `SolicitudControllerTest`; POST real |
| Sin JWT en el contexto, `AnalistaAutenticado` producía un 500 | `AuthenticationCredentialsNotFoundException` caía en el handler genérico | Handler de `AuthenticationException` → 401 | Prueba del handler 401 (T-06) |
| `JwtConfigTest` esperaba solo `ROLE_ANALISTA` | Spring Security 7 agrega la autoridad `FACTOR_BEARER` | La prueba compara solo las autoridades `ROLE_` | `JwtConfigTest` |
| `gradlew.bat` falla desde Git Bash con la ruta del proyecto | La carpeta tiene un espacio (`Prueba IAS`) | Ejecutar desde PowerShell | README |
