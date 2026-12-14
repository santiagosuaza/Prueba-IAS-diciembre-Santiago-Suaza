# Criterios obligatorios de revisión

> Fuente única de verdad para planificador, desarrollador, tester y revisor. **Son obligatorios**: si un skill o una decisión anterior los contradice, ganan estos criterios. Por encima de ellos solo está el enunciado del reto.
> Cada criterio lleva su **cómo se cumple aquí** y su **cómo se verifica**.
> Stack: Gradle + WebFlux + R2DBC (ADR-003). Proyecto en `prueba/`; las rutas `src/...` son relativas a `prueba/`.

## 1. Arquitectura
| Criterio | Cómo se cumple aquí | Verificación |
|---|---|---|
| Hexagonal / clean | Paquetes `domain` → `application` → `infrastructure` (ver estructura abajo) | Revisar árbol de paquetes |
| Separación controllers / use cases / domain / infrastructure | Controllers en `infrastructure/entrypoints/web/<agregado>`, casos de uso en `application/usecase/<agregado>`, modelo y puertos (`gateways/`) en `domain/model/<agregado>` | Ídem |
| Dominio sin Spring/R2DBC/Jackson/frameworks | `domain/model` y `domain/exception` solo importan `java.*`. `domain/model/*/gateways` puede importar además `reactor.core.publisher.{Mono,Flux}` (ADR-003) | `grep -rnE "import (org\.springframework\|jakarta\.\|com\.fasterxml\|lombok\|io\.r2dbc)" src/main/java --include=*.java \| grep /domain/` → vacío; `grep -rn "import reactor" src/main/java \| grep /domain/ \| grep -v /gateways/` → vacío |
| Sin lógica de negocio en controllers ni repositories | Reglas en el modelo de dominio; el caso de uso solo orquesta | Revisión de código |

### Estructura de paquetes obligatoria
```
com.ias.prueba
├── domain/
│   ├── model/
│   │   └── <agregado>/       # entidades y value objects RICOS (comportamiento + invariantes), sin setters públicos, solo java.*
│   │       └── gateways/     # puertos de salida de ese agregado (repositorios, catálogos) que devuelven Mono/Flux
│   └── exception/            # excepciones de negocio diferenciadas (NoEncontradoException, ReglaNegocioException, ConflictoException)
├── application/
│   └── usecase/<agregado>/   # un caso de uso por clase, devuelve Mono/Flux, @Transactional aquí
└── infrastructure/
    ├── entrypoints/web/
    │   ├── <agregado>/       # controllers WebFlux + dto/in + dto/out + mapper/
    │   └── error/            # GlobalExceptionHandler y formato de errores
    ├── drivenadapters/
    │   └── r2dbc/<agregado>/ # @Table, ReactiveCrudRepository, mapper/, adapter (implementa el gateway); otra tecnología = otra carpeta (redis/, configuracion/)
    ├── security/             # solo si hay autenticación (SecurityWebFilterChain)
    └── config/               # beans de configuración y @ConfigurationProperties
```
Si el reto tiene varios módulos de negocio, se repite la estructura dentro de `com.ias.prueba.<modulo>`.

## 2. Controllers
| Criterio | Cómo se cumple aquí |
|---|---|
| Delgados, solo orquestan request/response | `@Valid @RequestBody` DTO → mapper → caso de uso → `.map(mapper)` → `Mono<ResponseEntity<XxxResponse>>` (o `Flux<XxxResponse>` en listados). Sin `if` de negocio |
| Solo DTOs (no entidades) | Reciben `XxxRequest` (`dto/in`) y devuelven `XxxResponse` (`dto/out`), ambos `record` |
| Bean Validation en la frontera | `@NotNull`, `@NotBlank`, `@Size`, `@Positive`, `@Digits`… en los `record` de entrada |
| Errores centralizados con `@ControllerAdvice` | Un único `GlobalExceptionHandler` (`@RestControllerAdvice`) → `ProblemDetail` (RFC 9457). La validación en WebFlux llega como `WebExchangeBindException` |
| Sin bloqueos | Nunca `.block()`, `blockFirst/Last`, `subscribe()` manual, `Thread.sleep` ni JDBC en controllers, casos de uso ni adaptadores |

## 3. Casos de uso / servicios
| Criterio | Cómo se cumple aquí |
|---|---|
| SRP por clase y método | Una clase = un caso de uso con un método público `ejecutar(...)` que devuelve `Mono`/`Flux`; pasos privados con nombre de negocio |
| Sin métodos "god" | Respetar límites de la sección 9 (una cadena reactiva larga cuenta como método largo: extraer pasos a métodos privados) |
| Inyección por constructor | Campos `private final`, constructor único, sin `@Autowired` en campos |
| Sin lógica de persistencia ni HTTP | Dependen solo de puertos del dominio; no importan `org.springframework.data`, `io.r2dbc`, `ResponseEntity`, `HttpStatus` ni DTOs REST |
| Errores reactivos | Vacío → `switchIfEmpty(Mono.error(new NoEncontradoException(...)))`; las reglas del dominio pueden lanzar dentro de `map/flatMap` (Reactor lo convierte en señal de error) |

## 4. Dominio
| Criterio | Cómo se cumple aquí |
|---|---|
| Dominio rico con reglas de negocio | Las reglas `RN-xx` viven como métodos del modelo (`pedido.confirmar()`, `cuenta.debitar(monto)`), síncronos y puros |
| Sin entidades anémicas | Sin setters públicos; estado cambia solo por métodos de negocio (o devuelven una copia nueva); invariantes validadas en fábrica/constructor |
| Sin dependencias a frameworks | Ver sección 1 |

## 5. Persistencia
| Criterio | Cómo se cumple aquí |
|---|---|
| Repositories solo acceden a datos | `ReactiveCrudRepository` (Spring Data R2DBC) + adaptador que mapea dominio ↔ entidad; nada más |
| Sin lógica de negocio ni validaciones | Las validaciones van en DTO (forma) y dominio (reglas); la BD solo con constraints `NOT NULL/UNIQUE/CHECK` como última defensa |
| `@Transactional` correcto | En el caso de uso (`application`), sobre métodos que devuelven `Mono`/`Flux` (usa el `R2dbcTransactionManager`); `readOnly = true` en consultas; nunca en controllers ni entidades |
| Entidades de persistencia no salen de infraestructura | El adaptador devuelve modelos de dominio; las clases `@Table` solo se usan en `drivenadapters` |
| Esquema por Flyway | Migraciones `V<n>__*.sql` aplicadas por Flyway vía JDBC al arrancar; no hay `ddl-auto` en R2DBC |

## 6. DTOs y mapeos
| Criterio | Cómo se cumple aquí |
|---|---|
| Separación DTO inbound / outbound / dominio | `dto/in/*Request`, `dto/out/*Response`, `domain/model/*`. Nunca se reutiliza un DTO como modelo |
| Mappers consistentes (MapStruct o dedicados) | **Mappers dedicados manuales** (ADR-002): `XxxRestMapper` (Request→dominio, dominio→Response) y `XxxPersistenceMapper` (dominio↔entidad), clases `final` con métodos estáticos o componentes sin estado. Son síncronos: se usan dentro de `map(...)` |
| Sin lógica de negocio en mappers | Solo copian/convierten campos; cálculos y defaults de negocio van en el dominio |
| DTOs de entrada ignoran campos desconocidos | `@JsonIgnoreProperties(ignoreUnknown = true)` en cada `record` de `dto/in` |

## 7. Manejo de errores
| Criterio | Cómo se cumple aquí |
|---|---|
| Excepciones de negocio diferenciadas | Jerarquía en `domain/exception`: base `NegocioException` + `NoEncontradoException`, `ReglaNegocioException`, `ConflictoException` (con código de negocio) |
| Códigos HTTP coherentes | 400 validación (`WebExchangeBindException`, `ServerWebInputException` por JSON malformado) · 401 sin autenticar · 403 sin permiso · 404 no encontrado · 409 conflicto/duplicado (`OptimisticLockingFailureException`, `DuplicateKeyException`) · 422 regla de negocio · 500 inesperado. 201 + `Location` al crear, 204 sin cuerpo |
| Sin stacktraces ni mensajes técnicos al cliente | `server.error.include-stacktrace=never`; handler genérico responde "Error interno" |
| Logs con nivel adecuado y sin datos sensibles | `WARN` para errores de negocio/validación, `ERROR` (con stacktrace solo en log) para inesperados, `INFO` para eventos de negocio relevantes, nunca `System.out`. Nunca loguear contraseñas, tokens, documentos completos ni el body entero |

## 8. Null-safety
| Criterio | Cómo se cumple aquí | Verificación |
|---|---|---|
| Sin `Optional.get()` sin validar | `orElseThrow(...)`, `map`, `orElse` | `grep -rn "\.get()" src/main/java` y revisar cada uno |
| Sin `get(0)` sin verificar | `stream().findFirst()` o verificar `isEmpty()` antes | `grep -rn "get(0)" src/main/java` |
| Sin `null` en Reactor | Nunca `Mono.just(null)` ni devolver `null` en `map`: usar `Mono.justOrEmpty`, `Mono.empty()` y `switchIfEmpty`/`defaultIfEmpty` | Revisión |
| Defaults seguros | Colecciones vacías (`List.of()`, `Flux.empty()`), nunca `null`; `Objects.requireNonNull` en fábricas de dominio | Revisión |

## 9. Calidad y SOLID
| Criterio | Límite |
|---|---|
| Longitud de método | **≤ 30 líneas** |
| Complejidad ciclomática | **≤ 6** por método (cada `if`, `case`, `&&`, `\|\|`, `?:`, `catch`, bucle suma 1). Variantes de regla → Strategy con `Map<Tipo, Estrategia>` |
| Tamaño de clase | **≤ 10 métodos y ~150 líneas**. Si `GlobalExceptionHandler` o `SecurityConfig` crecen, dividir |
| Sin duplicación | Extraer a método privado, value object o utilidad en `infrastructure/config` |

## 10. Pruebas
| Criterio | Cómo se cumple aquí |
|---|---|
| JUnit 5 + Mockito correctos | `@ExtendWith(MockitoExtension.class)`, `@Mock`, `@InjectMocks`; sin stubs innecesarios (strict stubs) |
| Reactivo verificado | Todo `Mono`/`Flux` se verifica con `StepVerifier` (`expectNext`/`assertNext`, `expectErrorMatches`, `verifyComplete`). Prohibido `.block()` en pruebas salvo justificación |
| Tests por capa | Dominio, caso de uso, controller (`WebTestClient.bindToController`), mapper, adaptador de persistencia, handler de errores |
| Sin `@SpringBootTest` innecesario | Ninguno salvo petición explícita (ADR-001); tampoco `@WebFluxTest` ni `@DataR2dbcTest` |
| Nombres en español con patrón BDD | `dado<Contexto>_cuando<Accion>_entonces<Resultado>()` + comentarios `// Dado`, `// Cuando`, `// Entonces` |
| Escenarios feliz, error y borde | Mínimo los tres por cada regla `RN-xx`; bordes con `@ParameterizedTest` |
| Aserciones significativas | Verificar valores concretos, excepción + mensaje, `verify` con argumentos. **Prohibido** que una prueba solo tenga `assertNotNull` |

## 11. Seguridad
| Criterio | Cómo se cumple aquí |
|---|---|
| Sin secretos hardcodeados | `${DB_PASSWORD}`, `${JWT_SECRET}` por variable de entorno; `.env` en `.gitignore`; `.env.example` sin valores reales |
| Validación de entrada | Bean Validation con límites de tamaño en todos los DTO de entrada |
| Sin datos sensibles en logs | Ver sección 7 |
| Seguridad coherente con el reto | Si hay auth: `SecurityWebFilterChain` reactiva. Si no: `spring-boot-starter-security` fuera de `build.gradle` (si queda, todo responde 401 con contraseña generada) |
| Dependencias sin vulnerabilidades conocidas | Versiones gestionadas por el BOM de la última versión estable de Spring Boot; sin versiones fijadas a mano salvo springdoc. Escaneo OWASP dependency-check si hay tiempo (si no, anotado en RIESGOS) |

## 12. Build
| Criterio | Cómo se cumple aquí | Verificación |
|---|---|---|
| Build en verde | `.\gradlew.bat build` compila y pasa las pruebas | Salida real `BUILD SUCCESSFUL` |
| Sin dependencias sin uso | Solo las del plan; quitar lo que no se use (p.ej. security si no hay auth, actuator si no se expone health) | Revisar `build.gradle` contra los imports reales (`grep -rn "import <paquete>" src`); Gradle no trae `dependency:analyze` |
| Starters correctos | Usar `spring-boot-starter-*` en lugar de librerías sueltas (excepto `spring-jdbc` + `mysql-connector-j` para Flyway, `r2dbc-mysql`, `flyway-mysql`, `reactor-test`, springdoc) | Revisar `build.gradle` |
| Versiones alineadas con el stack | Java 21 (toolchain), Boot estable, MySQL 8.4; sin versiones SNAPSHOT/M/RC del framework ni repositorios snapshot | Revisar `build.gradle` |
