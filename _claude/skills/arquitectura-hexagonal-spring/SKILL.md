---
name: arquitectura-hexagonal-spring
description: Usar al diseñar o crear la estructura del proyecto Spring Boot reactivo (WebFlux + R2DBC), nuevos casos de uso, entidades de dominio o endpoints. Define la arquitectura hexagonal ligera, SOLID y convenciones de paquetes.
---

# Arquitectura hexagonal ligera con Spring Boot reactivo (WebFlux + R2DBC)

> **Criterios obligatorios de revisión:** `docs/CRITERIOS-REVISION.md` manda sobre este skill. Puntos clave:
> - Estructura `domain / application / infrastructure` y paquetes por agregado en cada capa: `domain/model/<agregado>/gateways`, `application/usecase/<agregado>`, `entrypoints/web/<agregado>/{dto/in, dto/out, mapper}` + `entrypoints/web/error`, `drivenadapters/r2dbc/<agregado>/mapper`.
> - Dominio **rico**: reglas como métodos del modelo, sin setters públicos, solo `java.*`. Los puertos (`domain/model/<agregado>/gateways`) pueden devolver `Mono`/`Flux` (ADR-003).
> - **Mappers dedicados manuales** (`XxxRestMapper`, `XxxPersistenceMapper`), sin lógica de negocio (ADR-002).
> - DTOs de entrada `record` con Bean Validation y `@JsonIgnoreProperties(ignoreUnknown = true)`.
> - Límites: método ≤ 30 líneas, complejidad ≤ 6, clase ≤ 10 métodos / ~150 líneas, sin duplicación.
> - Null-safety: nada de `Optional.get()`, `get(0)` sin verificar ni `null` dentro de Reactor; colecciones vacías en vez de `null`.
> - **Nada bloqueante**: sin `.block()`, `subscribe()` manual, JDBC ni `Thread.sleep` en la cadena.
> - Logs: `WARN` negocio/validación, `ERROR` inesperados, sin datos sensibles; nunca `System.out`.
> - **No se simplifica a capas clásicas**: hexagonal/clean es obligatoria aunque el reto sea pequeño.

## Estructura de paquetes (proyecto `prueba/`)
```
com.ias.prueba
├── domain/
│   ├── model/
│   │   └── pedido/           # Pedido, LineaPedido, EstadoPedido: entidades y VOs ricos (sin anotaciones)
│   │       └── gateways/     # PedidoRepositoryPort: Mono<Pedido> buscarPorId(Long id) ...
│   └── exception/            # NegocioException + NoEncontrado/ReglaNegocio/Conflicto
├── application/
│   └── usecase/pedido/       # CrearPedidoUseCase.ejecutar(cmd): Mono<Pedido>, @Transactional
└── infrastructure/
    ├── entrypoints/web/
    │   ├── pedido/           # PedidoController, dto/in, dto/out, mapper/
    │   └── error/            # GlobalExceptionHandler
    ├── drivenadapters/
    │   └── r2dbc/pedido/     # PedidoEntity (@Table), PedidoR2dbcRepository, mapper/, PedidoPersistenceAdapter
    ├── security/             # solo si hay auth (SecurityWebFilterChain)
    └── config/
```
Un paquete por agregado con el **mismo nombre en cada capa**: para seguir «pedido» se abre `pedido/` en cada nivel. Los puertos viven junto al agregado que sirven (`gateways/`), no en un `port/` global. Los adaptadores de salida se separan por tecnología (`r2dbc/`, `redis/`, `configuracion/`). Varios módulos de negocio grandes → se repite todo dentro de `com.ias.prueba.<modulo>`.

## Reglas
- La dependencia apunta hacia adentro: infrastructure → application → domain. El modelo de dominio no importa Spring, R2DBC, Jackson ni Reactor; solo los puertos usan `Mono`/`Flux`.
- Las reglas de negocio son **síncronas y puras** en el modelo; lo reactivo es solo la orquestación en el caso de uso.
- Un caso de uso = una clase con un método público (`CrearPedidoUseCase.ejecutar(cmd)`) que devuelve `Mono`/`Flux`. SRP.
- Invariantes en el constructor/fábrica del modelo (no se puede crear un objeto inválido). Value objects para conceptos con reglas (Dinero, Email, RangoFechas).
- Controllers WebFlux **anotados** y delgados: `@Valid @RequestBody` → mapper → caso de uso → `.map(mapper)` → código HTTP correcto (201 + Location al crear, 204 sin cuerpo, 404, 409 conflicto, 422 regla de negocio, 400 validación).
- Mappers dedicados manuales por frontera, síncronos, usados dentro de `map(...)` — más fáciles de explicar que MapStruct en 2 h (ADR-002).
- Open/Closed: variantes de una regla (tarifas, descuentos) → Strategy con `Map<Tipo, Estrategia>` inyectado, no `switch` creciente.
- Dependency Inversion: el caso de uso depende de `PedidoRepositoryPort`, no de `ReactiveCrudRepository`.

## Plantilla de flujo reactivo
```java
// application/usecase/pedido
@Service
public class ConfirmarPedidoUseCase {
  private final PedidoRepositoryPort pedidos;
  public ConfirmarPedidoUseCase(PedidoRepositoryPort pedidos) { this.pedidos = pedidos; }

  @Transactional
  public Mono<Pedido> ejecutar(Long id) {
    return pedidos.buscarPorId(id)
        .switchIfEmpty(Mono.error(new NoEncontradoException("Pedido " + id + " no existe")))
        .map(Pedido::confirmar)            // regla de dominio síncrona; si lanza, Reactor la convierte en error
        .flatMap(pedidos::guardar);
  }
}

// infrastructure/entrypoints/web/pedido
@RestController
@RequestMapping("/pedidos")
class PedidoController {
  private final CrearPedidoUseCase crear;
  PedidoController(CrearPedidoUseCase crear) { this.crear = crear; }

  @PostMapping
  Mono<ResponseEntity<PedidoResponse>> crear(@Valid @RequestBody CrearPedidoRequest request) {
    return crear.ejecutar(PedidoRestMapper.aComando(request))
        .map(PedidoRestMapper::aResponse)
        .map(r -> ResponseEntity.created(URI.create("/pedidos/" + r.id())).body(r));
  }
}
```

## Cuándo simplificar
No aplica: los criterios obligatorios exigen hexagonal/clean. Para retos pequeños se reduce el número de clases (p.ej. sin `port/in`), nunca la separación de capas.

## Plantilla de manejo de errores (WebFlux)
```java
@RestControllerAdvice
class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(NoEncontradoException.class)
  ProblemDetail noEncontrado(NoEncontradoException e) {
    log.warn("Recurso no encontrado: {}", e.getMessage());
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
  }
  @ExceptionHandler(ReglaNegocioException.class)
  ProblemDetail regla(ReglaNegocioException e) {
    var pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    pd.setProperty("codigo", e.codigo());
    return pd;
  }
  @ExceptionHandler(WebExchangeBindException.class)          // Bean Validation en WebFlux (no MethodArgumentNotValidException)
  ProblemDetail validacion(WebExchangeBindException e) {
    var pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos de entrada inválidos");
    pd.setProperty("errores", e.getFieldErrors().stream()
        .map(f -> Map.of("campo", f.getField(), "mensaje", String.valueOf(f.getDefaultMessage()))).toList());
    return pd;
  }
  @ExceptionHandler(ServerWebInputException.class)           // JSON malformado o tipo inválido
  ProblemDetail entradaInvalida(ServerWebInputException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Cuerpo de la petición inválido");
  }
  @ExceptionHandler({OptimisticLockingFailureException.class, DuplicateKeyException.class})
  ProblemDetail conflicto(Exception e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "El recurso fue modificado o ya existe, reintente");
  }
  @ExceptionHandler(Exception.class)
  ProblemDetail generico(Exception e) {
    log.error("Error no controlado", e);           // se loguea, NO se expone
    return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno");
  }
}
```
Si pasa de 10 métodos, dividir (p.ej. `NegocioExceptionHandler` y `TecnicoExceptionHandler`).

## Al terminar un diseño
Registrar en `docs/DECISIONES.md`: decisión, alternativas consideradas, por qué, consecuencias.
