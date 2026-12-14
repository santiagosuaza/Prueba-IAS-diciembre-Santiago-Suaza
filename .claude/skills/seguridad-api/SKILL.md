---
name: seguridad-api
description: Usar al exponer endpoints, recibir datos de entrada, manejar credenciales/configuración, errores o datos personales, y como revisión de seguridad antes de entregar. Basado en OWASP API Security Top 10.
---

# Seguridad por diseño en la API

## Checklist (revisar antes de entregar)
- [ ] **Validación de entrada** en todos los DTOs: `@NotNull`, `@NotBlank`, `@Size`, `@Positive`, `@Email`, `@Pattern`, `@Digits` para dinero. Límites de tamaño en strings y listas.
- [ ] **Sin inyección**: solo consultas parametrizadas (Spring Data R2DBC: métodos derivados, `@Query` con `:parametro` o `DatabaseClient.bind`). Nada de concatenar SQL.
- [ ] **Sin fuga de información**: errores vía ProblemDetail genéricos; `server.error.include-stacktrace=never`; logs sin contraseñas, tokens ni datos personales completos.
- [ ] **Mass assignment**: los DTOs de entrada solo tienen los campos que el cliente puede enviar (nunca `id`, `estado`, `saldo` si los calcula el sistema). No aceptar entidades de persistencia (`@Table`) en controllers.
- [ ] **Autorización a nivel de objeto (BOLA)**: si el reto tiene usuarios/dueños, verificar que el recurso pertenece al solicitante, no solo que existe.
- [ ] **Secretos**: credenciales por variables de entorno (`${DB_PASSWORD}`), `.env` en `.gitignore`, `.env.example` sin valores reales.
- [ ] **Paginación y límites**: `size` máximo (p.ej. 100) para evitar consumo excesivo de recursos.
- [ ] **Idempotencia** en operaciones que no deben duplicarse (pagos, reservas): header `Idempotency-Key` o restricción UNIQUE (ver `concurrencia-redis-cache`).
- [ ] **Dependencias**: versiones estables gestionadas por el BOM de Spring Boot; no agregar librerías innecesarias; `build.gradle` sin librerías sin uso (revisar contra los imports; si no hay auth, sin `spring-boot-starter-security`); sin vulnerabilidades conocidas (escaneo OWASP `dependency-check` si hay tiempo, si no, anotar en RIESGOS).
- [ ] **Logs**: `WARN` negocio/validación, `ERROR` inesperados; nunca contraseñas, tokens, documentos completos ni bodies enteros (criterios obligatorios §7 y §11 en `docs/CRITERIOS-REVISION.md`).
- [ ] **Actuator**: exponer solo `health` e `info`.

## Autenticación (solo si el reto la pide)
- Stack reactivo: `@EnableWebFluxSecurity` + `SecurityWebFilterChain` (`ServerHttpSecurity`) + `spring-boot-starter-oauth2-resource-server` con JWT (`NimbusReactiveJwtDecoder`), API stateless (`NoOpServerSecurityContextRepository`), CSRF deshabilitado solo por ser API stateless con tokens (justificarlo). Spring Authorization Server **no** aplica: solo funciona sobre Servlet.
- **Login por defecto (`POST /auth/login`), siempre que el reto use token.** Probado en la prueba de libranza (ADR-018):
  - Contrato: `{"usuario","clave"}` → 200 `{access_token, token_type: "Bearer", expires_in}`; 400 si falta un campo; 401 `ProblemDetail` «Usuario o clave incorrectos», **idéntico** para usuario inexistente y clave mala.
  - Hexagonal: puertos `CredencialesPort.autenticar(usuario, clave): Mono<Acreditado>` y `EmisorTokenPort.emitir(acreditado): TokenAcceso` en `domain/model/<agregado>/gateways`; caso de uso `IniciarSesionUseCase` con `switchIfEmpty(Mono.error(new CredencialesInvalidasException(usuario)))`.
  - Usuarios de demo en `application.yml` (`seguridad.usuarios: [{usuario, clave: "{bcrypt}...", agencia/rol...}]`), con hash BCrypt **real** generado con jshell y clave `demo1234`; uno con rol distinto para probar el 403. Tabla solo si el reto ya la tiene o la pide.
  - BCrypt cuesta ~100 ms: `Mono.fromCallable(() -> encoder.matches(...)).subscribeOn(Schedulers.boundedElastic())`. Si el usuario no existe, comparar contra un hash ficticio para que el tiempo no revele qué usuarios existen.
  - Emisor: `NimbusJwtEncoder(new ImmutableSecret<>(clave))` con la **misma** clave y claims que valida el decoder; `Clock` inyectado; `vigencia-horas` validada en el constructor (`IllegalStateException` si ≤ 0, para fallar al arrancar y no con 500 en cada login).
  - `LoginRequest` con `@NotBlank`, `@Size(max=72)` en la clave (límite de BCrypt) y `toString()` con `clave=****`; el `toString` de las properties enmascara el secreto. Log WARN del intento fallido con el usuario (sin `\r\n`) y nunca la clave.
  - Handler propio con `@Order(Ordered.HIGHEST_PRECEDENCE)` si el `GlobalExceptionHandler` ya llega a 10 métodos.
  - `SeguridadConfig`: solo `pathMatchers(HttpMethod.POST, "/auth/login").permitAll()`.
  - Riesgo a registrar: fuerza bruta (sin bloqueo por intentos ni rate limit); mitigación en producción con IdP corporativo.
- Contraseñas con `BCryptPasswordEncoder` / `DelegatingPasswordEncoder`. Nunca guardar en texto plano.
- Autorización por rol con `@PreAuthorize` (`@EnableReactiveMethodSecurity`, métodos que devuelven `Mono`/`Flux`) o reglas `pathMatchers(...).hasRole(...)` en `SecurityWebFilterChain`.
- **Token emitido localmente (sin login):** Resource Server HS256 con `NimbusReactiveJwtDecoder.withSecretKey(...)` y una herramienta `generarToken` (tarea Gradle sobre `src/test`) que firma con el mismo secreto. El secreto va con **valor por defecto de desarrollo** (`${JWT_SECRET:un-secreto-local-de-al-menos-32-bytes-0123}`, ≥ 32 bytes) y la herramienta usa el mismo por defecto: así la app arranca desde el IDE sin configurar nada (sin él falla con `Could not resolve placeholder 'JWT_SECRET'`). Documentar en el ADR que ese valor es conocido y que todo despliegue real debe definir `JWT_SECRET`.
- Claims propios (`agencia`, `rol`): validarlos con un `OAuth2TokenValidator` y mapear `rol` → `ROLE_<rol>` con un converter. **Spring Security 7** añade además la autoridad `FACTOR_BEARER`: en las pruebas comparar solo las autoridades `ROLE_`.
- Manejar `AuthenticationException` en el `@RestControllerAdvice` → 401 (si no, `AuthenticationCredentialsNotFoundException` cae en el handler genérico y responde 500).
- Datos personales en `record` (documento, celular, correo): sobrescribir `toString()` enmascarado en el value object y en el DTO de entrada, porque el `toString` automático los filtra a los logs.
- **Sin auth en el reto:** quitar `spring-boot-starter-security` de `build.gradle` (si queda, todo responde 401 con contraseña generada).
- Si el reto no pide autenticación: **no inventarla**, pero mencionar en `docs/RIESGOS.md` cómo se agregaría y el riesgo de no tenerla.

## Datos personales
- Minimizar: guardar y devolver solo lo que el negocio necesita. Enmascarar en respuestas/logs (documento `****1234`).
- Mencionar Ley 1581 de 2012 (habeas data, Colombia) en la sustentación si el reto maneja datos personales.
