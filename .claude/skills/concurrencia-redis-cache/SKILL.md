---
name: concurrencia-redis-cache
description: Usar cuando el reto involucre accesos concurrentes (saldos, cupos, inventario, reservas), operaciones que no deben duplicarse, procesamiento asíncrono o necesidades de rendimiento/caché en el stack reactivo (WebFlux + R2DBC). Explica cuándo usar BD, Redis reactivo o mensajería y cómo hacerlo.
---

# Concurrencia, idempotencia, caché y asincronía (reactivo)

## Árbol de decisión (de lo más simple a lo más complejo)
1. ¿La BD puede garantizar el invariante? → `UNIQUE`, `CHECK`, `UPDATE … WHERE condición` atómico (`@Modifying @Query` → `Mono<Integer>`), `@Version`. **Preferir esto** (una sola fuente de verdad, fácil de defender). Detalle en `persistencia-mysql-r2dbc`.
2. ¿Hay alta contención sobre una fila? → `SELECT … FOR UPDATE` con `@Query` dentro de la transacción del caso de uso, transacción corta.
3. ¿Varias instancias de la app coordinando algo que no está en una fila (p.ej. un job, un recurso externo)? → lock distribuido en Redis (`SET key valor NX PX ttl` + liberar con script que compara el valor).
4. ¿Hay que evitar duplicados por reintentos del cliente? → idempotencia.
5. ¿Lecturas costosas y repetidas, tolerantes a datos levemente desactualizados? → caché Redis.
6. ¿Trabajo lento que no debe bloquear la respuesta o integración desacoplada? → asincronía reactiva (ver abajo), o RabbitMQ si se pide/justifica.

Documentar en `docs/DECISIONES.md` qué nivel se eligió y por qué no el anterior.

## Redis reactivo (solo si el reto lo justifica)
- Dependencia: `spring-boot-starter-data-redis-reactive`. Configuración: `spring.data.redis.host=${REDIS_HOST:localhost}`, `spring.data.redis.port=${REDIS_PORT:6379}`.
- Usar `ReactiveStringRedisTemplate` dentro de un **adaptador** que implementa un puerto (`CachePort`, `IdempotenciaPort`); el caso de uso no conoce Redis.
- **No usar `@Cacheable` sobre métodos que devuelven `Mono`/`Flux`**: es menos explícito y difícil de explicar; la caché se escribe en el adaptador.

## Idempotencia
- Cliente envía `Idempotency-Key`. Registrar la clave de forma atómica:
  ```java
  Mono<Boolean> registrar(String clave) {
    return redis.opsForValue().setIfAbsent("idem:" + clave, "EN_PROCESO", Duration.ofHours(24));
  }
  ```
  `true` → procesar y guardar la respuesta en la clave; `false` → devolver la respuesta guardada, o 409 si sigue "EN_PROCESO".
- Alternativa sin Redis: tabla `idempotencia` con `UNIQUE(clave)`; la violación llega como `DuplicateKeyException`.

## Caché (patrón cache-aside explícito)
```java
public Mono<Producto> buscar(Long id) {
  var clave = "producto:" + id;
  return redis.opsForValue().get(clave).map(this::deserializar)
      .switchIfEmpty(Mono.defer(() -> repositorio.buscarPorId(id)
          .flatMap(p -> redis.opsForValue().set(clave, serializar(p), Duration.ofMinutes(10)).thenReturn(p))))
      .onErrorResume(RedisConnectionFailureException.class, e -> repositorio.buscarPorId(id));  // Redis caído → BD
}
// En escrituras: redis.delete(clave) después de guardar.
```
- Cachear DTOs/records serializables (JSON), no entidades de persistencia.
- Explicar estrategia de invalidación y TTL (riesgo: datos obsoletos). Si Redis cae, degradar a BD (riesgo R3).

## Asincronía en WebFlux
- WebFlux ya es no bloqueante: el event loop atiende muchas peticiones con pocos hilos. **No usar `@Async`, `CompletableFuture` ni hilos virtuales** en la cadena reactiva.
- Paralelizar llamadas independientes: `Mono.zip(a, b)` / `Flux.merge(...)`, siempre con `.timeout(Duration.ofSeconds(n))`.
- Si una librería es bloqueante y no hay alternativa: `Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())` (documentarlo).
- Trabajo "dispara y olvida" tras responder: `Sinks.many().unicast()` o publicar a RabbitMQ; nunca `subscribe()` suelto dentro de un caso de uso (pierde errores y la transacción).
- Reintentos acotados: `retryWhen(Retry.backoff(3, Duration.ofMillis(100)).filter(e -> e instanceof OptimisticLockingFailureException))`.
- RabbitMQ (`docker compose --profile mq up -d`): solo si el enunciado lo pide; colas durables, ack manual o reintentos + DLQ, consumidores idempotentes.

## Probar
Siempre acompañar con la prueba de concurrencia de `pruebas-calidad` (unitaria del caso de uso ante 0 filas / conflicto + prueba manual con peticiones simultáneas) que demuestre el invariante.
