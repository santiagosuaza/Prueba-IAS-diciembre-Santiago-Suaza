# ADR-006: JWT HS256 firmado y validado localmente, sin endpoint de login; el token sale de una tarea Gradle

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: seguridad

## Problema
Anexo C y RNF de identidad: "Token firmado emitido localmente con analista, agencia y rol ANALISTA". Fuera de alcance: "endpoints o entidades adicionales" y "proveedor de identidad real".

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. `POST /auth/login` + tabla `usuario` | Flujo completo de login | Un endpoint y una entidad adicionales: prohibidos |
| 2. Resource Server con HS256 y secreto `JWT_SECRET` + herramienta `generarToken` en `src/test` | Cumple el contrato sin agregar superficie de ataque | El secreto simétrico permite emitir tokens a quien lo tenga |
| 3. RS256 con par de llaves | El API solo tiene la llave pública | Más configuración para un emisor que de todos modos es local |

## Decisión
Opción 2: `NimbusReactiveJwtDecoder.withSecretKey`; validador que exige firma, expiración y la claim `agencia`; `rol` → `ROLE_ANALISTA`. Sin token o token inválido → 401; otro rol → 403. El secreto debe tener al menos 32 bytes o la app no arranca, y nunca se versiona (`.env` en `.gitignore`).

Actualización: [ADR-018](ADR-018-endpoint-de-login.md) agrega `POST /auth/login` (usuarios de demo en configuración) a pedido de Santiago; emite el mismo token y `generarToken` queda como alternativa.

## Qué acepto a cambio
Riesgos R2 y R14 de `MATRIZ-RIESGOS.md`. En producción: IdP corporativo con RS256/JWKS.

Para arrancar en local sin configurar nada (por ejemplo desde el IDE), `application.yml` y `generarToken` traen un secreto por defecto **conocido y solo de desarrollo**: `${JWT_SECRET:un-secreto-local-...}`. Cualquier despliegue real debe definir `JWT_SECRET`; con el valor por defecto cualquiera podría firmar tokens.

## Evidencia
`infrastructure/security/{SeguridadConfig, JwtConfig, AnalistaAutenticado}`, `src/test/.../herramientas/GenerarToken.java`, tarea `generarToken` en `build.gradle`; `JwtConfigTest`, `AnalistaAutenticadoTest`; curl: 401 sin token y con token adulterado, 403 con `rol=AUDITOR`.
