# ADR-018: Endpoint `POST /auth/login` con usuarios de demostración en configuración y claves BCrypt

Estado: aceptada
Fecha y hora: 2026-12-14 15:45
Etiquetas: seguridad · alcance

## Problema
Santiago pidió un login como el de Postman: enviar usuario y clave y recibir el token, sin correr la tarea Gradle `generarToken` (ADR-006). El enunciado pide un token «emitido localmente» con analista, agencia y rol, y pone fuera de alcance los «endpoints o entidades adicionales» y el «proveedor de identidad real».

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Mantener solo `generarToken` (ADR-006) | Cumple el alcance al pie de la letra; sin superficie de ataque nueva | No se puede probar la API como un cliente real (Postman, Swagger) sin la consola de Gradle |
| 2. Login con usuarios en una tabla `usuario` (Flyway + R2DBC) | Flujo completo; usuarios administrables | Entidad y migración adicionales: el enunciado limita el modelo a dos entidades |
| 3. Login con usuarios de demostración en `application.yml` y claves en hash BCrypt | Sin tabla nueva; un solo endpoint; el token es idéntico al de `generarToken` y lo valida el mismo `JwtConfig` | Endpoint fuera del alcance literal; usuarios fijos en configuración |

## Decisión
Opción 3. `POST /auth/login` es público y responde `{access_token, token_type, expires_in}`. Hexagonal: puertos `CredencialesPort` y `EmisorTokenPort` en `domain/model/analista/gateways`, caso de uso `IniciarSesionUseCase`, adaptador `CredencialesConfiguracionAdapter` (lee `seguridad.usuarios`) y `JwtEmisorAdapter` (`NimbusJwtEncoder` con la clave de `JwtConfig.clave`). Las claves se comparan con `DelegatingPasswordEncoder` (bcrypt) en `boundedElastic`, porque BCrypt consume unos 100 ms de CPU y no debe ocupar el event loop. Usuario inexistente y clave incorrecta dan el mismo 401 («Usuario o clave incorrectos»), y si el usuario no existe se compara igual contra un hash ficticio para que el tiempo de respuesta no revele qué usuarios existen. `generarToken` se mantiene como alternativa.

## Qué acepto a cambio
- Desviación consciente del alcance: un endpoint adicional que el enunciado excluye, pedido explícitamente por Santiago.
- Usuarios de demostración fijos en configuración (todos con la clave `demo1234`, guardada solo como hash). Cambiarlos requiere redesplegar.
- Sin bloqueo por intentos fallidos ni límite de peticiones: riesgo de fuerza bruta contra el endpoint. En producción la autenticación iría a un IdP corporativo (OIDC, RS256/JWKS) que ya trae bloqueo, MFA y rate limit; esta API quedaría solo como Resource Server.
- El 401 se loguea en WARN con el usuario (sin la clave, saneado de saltos de línea).

## Evidencia
Código en `application/usecase/autenticacion`, `infrastructure/{config/SeguridadProperties, drivenadapters/configuracion/CredencialesConfiguracionAdapter, security/JwtEmisorAdapter, entrypoints/web/autenticacion}`. Prueba manual en el puerto 8090: login de `a.mejia` → 200 y su token da 200 en `GET /solicitudes/SOL-26-003989`; token de `p.vargas` → 404; token de `x.auditor` → 403; clave mala y usuario inexistente → 401 con cuerpo idéntico y tiempos similares (0,12 s y 0,11 s); `{}` → 400 con `errores`. Build con las 91 pruebas existentes en verde.
