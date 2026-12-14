---
name: diagnostico-problemas
description: Usar cuando algo falla (error de compilación, prueba roja, excepción en ejecución, contenedor que no arranca, resultado incorrecto o lento) en el proyecto reactivo Gradle + WebFlux + R2DBC. Aplica un método de hipótesis y evidencia en lugar de parches a ciegas.
---

# Diagnóstico y resolución de problemas

## Método
1. **Reproducir**: comando exacto y salida real. Si no se reproduce, no se ha entendido.
2. **Leer el error completo**: la causa raíz suele estar en el último `Caused by:` del stacktrace.
3. **Hipótesis**: listar 1–3 causas posibles ordenadas por probabilidad.
4. **Evidencia**: un experimento pequeño por hipótesis (log, consulta SQL, `curl`, prueba unitaria aislada). Cambiar una sola cosa a la vez.
5. **Corregir la causa**, no el síntoma. Agregar una prueba que hubiera detectado el error.
6. **Registrar** en `docs/DECISIONES.md` (sección “Problemas encontrados”) si fue relevante: síntoma → causa → solución. Es material valioso para la sustentación.

## Fallos frecuentes en este stack (Gradle + WebFlux + R2DBC + MySQL)
| Síntoma | Causa probable | Verificación / solución |
|---|---|---|
| `ConnectionFactoryBeanCreationException` al arrancar o en `contextLoads` | Falta `spring.r2dbc.url` | Revisar `application.properties` (`r2dbc:mysql://localhost:3306/app`) |
| Flyway no crea las tablas / `Table 'app.x' doesn't exist` | Falta `spring.flyway.url` JDBC o el driver `mysql-connector-j` | Flyway no usa R2DBC; `SELECT * FROM flyway_schema_history` |
| `Validate failed: Migrations have failed` / checksum | Se editó una migración aplicada | Nueva migración, o `docker compose down -v` en local |
| `BadSqlGrammarException: Unknown column` | Nombre de columna de `@Table`/`@Column` ≠ migración (no hay `ddl-auto` que lo detecte al arrancar) | `SHOW CREATE TABLE`, revisar nombres (snake_case) |
| `TransientDataAccessResourceException: Failed to update table … Row does not exist` | `save()` con `@Id` ya asignado → hace UPDATE en vez de INSERT | Insertar con `id = null` o implementar `Persistable.isNew()` |
| Endpoint responde 200 vacío / no guarda nada | El `Mono` nunca se suscribió (método devuelve `void`, `then()` mal puesto, `map` en lugar de `flatMap`) | Devolver el `Mono` hasta el controller; `flatMap` para llamadas que devuelven `Mono` |
| Prueba en verde pero no ejecutó nada | Falta `StepVerifier ... verify()` sobre el `Mono` | Toda prueba reactiva termina en `verify()`/`verifyComplete()` |
| `block()/blockFirst()/blockLast() are blocking, which is not supported in thread reactor-http-nio` | Llamada bloqueante en el event loop | Quitar el `.block()`; si es librería bloqueante, `subscribeOn(Schedulers.boundedElastic())` |
| `NullPointerException: The mapper returned a null value` | `map` devolvió `null` | `Mono.justOrEmpty`, `mapNotNull` o `switchIfEmpty` |
| Error de validación responde 500 en lugar de 400 | El handler captura `MethodArgumentNotValidException` (MVC) | En WebFlux es `WebExchangeBindException` |
| Todos los endpoints responden 401 | `spring-boot-starter-security` en el classpath sin `SecurityWebFilterChain` | Quitar la dependencia si no hay auth, o configurar la cadena |
| `OptimisticLockingFailureException` | Escritura concurrente con `@Version` | Es esperado: traducir a 409 o `retryWhen` acotado |
| `Deadlock found` | Orden de bloqueos inconsistente con `FOR UPDATE` | `SHOW ENGINE INNODB STATUS\G` |
| `Could not resolve ...` en Gradle | Sin red/caché o versión inexistente | `.\gradlew.bat build --refresh-dependencies`; revisar BOM |
| Puerto 8080/3306 ocupado | Otro proceso (o un `bootRun` anterior) | `netstat -ano \| findstr 8080` |
| Redis `Connection refused` | Contenedor caído | `docker exec pt-redis redis-cli ping` |
| `Could not resolve placeholder 'JWT_SECRET'` al arrancar desde IntelliJ | La run configuration no tiene la variable (la de PowerShell no llega al IDE) | Dar valor por defecto de desarrollo: `${JWT_SECRET:...}` (ver `seguridad-api`); la primera línea del log muestra el comando `java` real |
| Protegido responde 500 sin token en vez de 401 | `AuthenticationCredentialsNotFoundException` cae en el handler de `Exception` | `@ExceptionHandler(AuthenticationException.class)` → 401 |
| Campo JSON sale como `total_apagar` en lugar de `total_a_pagar` | `@JsonNaming(SnakeCaseStrategy)` no separa una letra suelta (`totalAPagar`) | `@JsonProperty("total_a_pagar")` en ese componente |
| Prueba de autoridades falla con `FACTOR_BEARER` de más | Spring Security 7 añade esa autoridad a todo JWT | Filtrar a las que empiezan por `ROLE_` |
| `POST /auth/login` responde **401 sin cuerpo** con `WWW-Authenticate: Bearer` (Postman o curl) | La app del 8080 se arrancó **antes** de agregar el login (en esa instancia la ruta no es `permitAll`); el 401 de credenciales malas sí trae `ProblemDetail` | `curl.exe -i` para ver cabeceras; `netstat -ano \| findstr 8080` para el PID; pedir a Santiago que reinicie la app en IntelliJ (no matarla). Verificar el código nuevo en `--server.port=8090` |
| Postman pega a otra URL o responde distinto con `{{baseUrl}}` | Hay un entorno seleccionado (p. ej. UAT) que define `baseUrl` y pisa la variable de colección | Seleccionar **No environment** o pasar el cursor por `{{baseUrl}}` para ver a qué resuelve |
| `gradlew.bat` falla desde Git Bash con «no se reconoce…» | Espacio en la ruta (`Prueba IAS`) | Ejecutar desde PowerShell, o `./gradlew` en Git Bash |
| Un commit arrastra archivos de otro agente / `index.lock` | Varios agentes con `git add -A` en paralelo | `git add` con rutas explícitas; si hay lock, esperar y reintentar (no borrarlo con un git vivo) |

## Herramientas
```powershell
docker compose ps; docker compose logs -f mysql
.\gradlew.bat test --tests "*NombreTest.metodo*" --info     # una prueba aislada (desde prueba/)
.\gradlew.bat build --stacktrace                            # error de build con traza
curl.exe -i http://localhost:8080/actuator/health
```
- Depurar una cadena: `.log("pedido")` temporal en el operador sospechoso, o `.checkpoint("descripcion")` para trazas legibles. Quitarlos antes de entregar.
- Ver SQL: `logging.level.org.springframework.r2dbc=DEBUG` temporal. Quitarlo antes de entregar.
