# Contexto para Claude Code — Prueba técnica IAS (Desarrollador de Software, back-end)

## Reglas no negociables
1. **El enunciado del reto manda.** Seguirlo al pie de la letra. Si el enunciado contradice algo de este archivo o de un skill, gana el enunciado, **salvo las preferencias de Santiago de la sección siguiente**, que se aplican igual y se registran como desviación consciente en un ADR.
2. Tiempo total: **2 h 15 min** (incluye preparación del equipo). Priorizar algo funcionando, probado y documentado sobre algo ambicioso a medias.
3. Toda decisión técnica debe poder **explicarla Santiago en la sustentación** (30 min). No introducir librerías, patrones ni “magia” que no se justifiquen por el negocio del reto. Registrar cada decisión en `docs/DECISIONES.md`.
4. Antes de escribir código: usar el skill `analizar-reto` y hacer **una sola ronda** de preguntas, solo de alcance. Después, el flujo sigue solo.
5. Commits pequeños y frecuentes (Conventional Commits en español). Nunca commitear `.env` ni secretos.

## Preferencias de Santiago (aplicar siempre, sin preguntar)
Vienen de la prueba de libranza (diciembre 2026) y ya están en los agentes y skills:
- **Login:** si el reto usa token, hay `POST /auth/login` (`{usuario, clave}` → `access_token`) con usuarios de demo en `application.yml` (BCrypt, clave `demo1234`), además de la tarea `generarToken`. Receta en `seguridad-api`.
- **Secreto JWT con valor por defecto de desarrollo** (`${JWT_SECRET:un-secreto-local-de-al-menos-32-bytes-0123}`) para arrancar desde IntelliJ sin configurar nada; documentado como conocido y solo local.
- **Paquetes por agregado en cada capa**, con los puertos en `gateways/` (ver `docs/CRITERIOS-REVISION.md` §1).
- **Flujo automático:** planificar → desarrollar → probar → revisar → corregir → documentar, sin pedir aprobación entre pasos.
- **No tocar la app de Santiago:** si el 8080 está ocupado, verificar en otro puerto (`--args=--server.port=8090`) y detener solo ese proceso.
- **Curls para PowerShell** (`curl.exe` con body desde archivo o `Invoke-RestMethod`) y ejemplos listos para Postman en el README.
- **Colección Postman siempre:** `postman/<reto>.postman_collection.json` (v2.1) con carpetas Login → casos felices → errores; el login guarda el token en variables de colección (`pm.collectionVariables.set`), el 201 guarda el id creado y cada request tiene tests del status y campos clave. Variable de colección `baseUrl = http://localhost:8080` y en el README: importar y usar **No environment** (un entorno como UAT con `baseUrl` la pisa). Receta en `documentacion-entrega`.

## Stack (reactivo, ADR-003)
- Java 21, Spring Boot 4 (start.spring.io), **Gradle Wrapper**. Proyecto en **`prueba/`**, paquete base **`com.ias.prueba`**.
- **Spring WebFlux** (controllers anotados que devuelven `Mono`/`Flux`) + **Spring Data R2DBC** (`io.asyncer:r2dbc-mysql`). Nada bloqueante en la cadena reactiva.
- MySQL 8.4 (Docker `pt-mysql`, usuario `app`/`app`, BD `app`; BD de pruebas `app_test`).
- **Flyway por JDBC** (Flyway no soporta R2DBC): `spring.flyway.url=jdbc:mysql://...` + `mysql-connector-j` + `spring-jdbc`. Sin JPA ni `ddl-auto`.
- Redis 7 (Docker `pt-redis`) con `ReactiveStringRedisTemplate` **solo si el reto lo justifica**.
- RabbitMQ opcional (`docker compose --profile mq up -d`) solo si el reto pide asincronía/eventos.
- Pruebas: JUnit 5 + Mockito + **reactor-test (`StepVerifier`)** + `WebTestClient.bindToController` (sin contexto Spring).
- springdoc-openapi **`springdoc-openapi-starter-webflux-ui`** para documentar el contrato.
- Spring Security **reactiva** (`SecurityWebFilterChain`) solo si el reto pide autenticación. Si no la pide, quitar `spring-boot-starter-security` de `build.gradle` (con él, todo responde 401).

## Arquitectura por defecto
Hexagonal (puertos y adaptadores) ligera, por módulo de negocio. Ver skill `arquitectura-hexagonal-spring`.
- `domain` sin dependencias de Spring/R2DBC/Jackson. Reglas de negocio e invariantes viven aquí. **Excepción única (ADR-003):** los puertos `domain/model/<agregado>/gateways` pueden devolver `reactor.core.publisher.Mono/Flux`; el modelo y las excepciones solo usan `java.*`.
- `application` = casos de uso (un servicio por caso de uso), orquesta con operadores Reactor y define transacciones (`@Transactional` sobre métodos que devuelven `Mono`/`Flux`).
- `infrastructure` = adaptadores: REST WebFlux (controllers + DTOs), persistencia R2DBC (`@Table` + `ReactiveCrudRepository`), Redis reactivo, mensajería.
**Criterios obligatorios de revisión en `docs/CRITERIOS-REVISION.md`**: hexagonal/clean siempre (no se simplifica a capas), dominio rico, DTOs in/out + mappers dedicados, null-safety, sin bloqueos, límites de tamaño/complejidad, pruebas BDD por capa. Verificar con el agente `revisor` (`/revisar`).

## Flujo de trabajo sugerido (con tiempos)
| Min | Actividad | Skill |
|---|---|---|
| 0–15 | Leer reto, preparar equipo si lo pide, extraer requisitos y reglas de negocio | `analizar-reto` |
| 15–30 | Modelo de dominio + datos + contrato API; registrar decisiones | `arquitectura-hexagonal-spring`, `persistencia-mysql-r2dbc` |
| 30–95 | Implementar por caso de uso con pruebas (TDD cuando aporte) | `pruebas-calidad`, `seguridad-api`, `concurrencia-redis-cache` |
| 95–115 | Pruebas de controllers con WebTestClient, manejo de errores, revisión de seguridad | `pruebas-calidad`, `seguridad-api` |
| 115–130 | README, decisiones, riesgos, cómo ejecutar | `documentacion-entrega` |
| 130–135 | Verificación final y entrega | checklist en `docs/CHECKLIST-ENTREGA.md` |
Después de entregar: `preparar-sustentacion`.

## Agentes y comandos (usarlos en este orden)
| Paso | Comando (lo escribe Santiago) | Agente que lanza | Produce |
|---|---|---|---|
| 1. Planificar | `/planificar <ruta o texto del enunciado>` | `planificador` (sin código) | `docs/ANALISIS.md`, `docs/PLAN.md` → una ronda de preguntas de alcance y **sigue solo** |
| 2. Implementar | `/desarrollar [T-xx … \| siguiente \| todo]` | `desarrollador` (no escribe pruebas) | Código de las tareas del plan |
| 3. Probar | `/probar [T-xx … \| todo]` | `tester` (no toca producción) | Pruebas unitarias + `docs/EVIDENCIA-PRUEBAS.md` |
| 4. Revisar | `/revisar [T-xx … \| todo]` | `revisor` (solo lectura) | `docs/REVISION.md`; `/revisar todo` es obligatorio antes de entregar |
- Si Santiago pide planificar/implementar/probar/revisar sin el comando, delegar en el agente correspondiente igualmente.
- **Flujo automático:** tras responder las preguntas de alcance de `/planificar`, los pasos 2 → 3 → 4 → documentación se encadenan solos, sin esperar aprobación entre ellos. No se salta ningún paso: los defectos del tester o revisor vuelven al `desarrollador` y se re-prueba/re-revisa. Solo se detiene por algo que únicamente Santiago puede hacer.
- Los skills de conocimiento (`arquitectura-hexagonal-spring`, `persistencia-mysql-r2dbc`, `pruebas-calidad`, `seguridad-api`, `concurrencia-redis-cache`, `diagnostico-problemas`, `documentacion-entrega`) los leen los agentes según la tarea; usarlos también en trabajo directo.
- Abrir Claude Code en la **raíz del kit** (no dentro de `prueba/`) para que carguen agentes y skills. `docs/` vive en la raíz; el código en `prueba/`.

## Comandos (PowerShell, desde `prueba/`; en Git Bash usar `./gradlew`)
```powershell
docker compose up -d                          # (desde la raíz) MySQL + Redis + Adminer (http://localhost:8081)
..\scripts\verificar-entorno.ps1              # chequeo de prerrequisitos
.\gradlew.bat build                           # compila + todas las pruebas
.\gradlew.bat test --tests "*CrearPedido*"    # pruebas filtradas
.\gradlew.bat bootRun                         # app en http://localhost:8080, Swagger en /swagger-ui.html
docker exec -it pt-mysql mysql -uapp -papp app
docker exec -it pt-redis redis-cli
```

## Estándares de código
- Nombres de dominio en el idioma del enunciado (si el reto está en español, el dominio en español).
- Inyección por constructor, clases `final` donde aplique, `record` para DTOs y value objects.
- Validación en el borde (Bean Validation en DTOs con `@Valid`) + invariantes en el dominio.
- Excepciones de dominio propias → `@RestControllerAdvice` → `ProblemDetail` (RFC 9457). Nunca exponer stacktraces.
- Reactivo: nunca `.block()`, `subscribe()` manual, `Thread.sleep` ni JDBC en la cadena; vacío → `switchIfEmpty(Mono.error(...))`; errores con `Mono.error`, no `throw` dentro de operadores asíncronos.
- Sin lógica de negocio en controllers ni en entidades de persistencia.
- No usar `float/double` para dinero: `BigDecimal` con escala y `RoundingMode` explícitos.
- Fechas con `java.time` (`Instant`/`LocalDate`), zona America/Bogota cuando importe al negocio.

## Cómo debe trabajar la IA
- Proponer antes de implementar cambios grandes; explicar el porqué en 1–3 líneas.
- Generar pruebas junto con el código, ejecutarlas y mostrar el resultado real; no declarar “funciona” sin evidencia.
- Ante un error: aplicar `diagnostico-problemas` (hipótesis → evidencia → causa raíz), no parches a ciegas.
- Mantener `docs/DECISIONES.md` y `docs/RIESGOS.md` actualizados a medida que se decide.
