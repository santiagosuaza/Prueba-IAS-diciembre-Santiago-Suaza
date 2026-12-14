---
name: persistencia-mysql-r2dbc
description: Usar al modelar tablas, escribir migraciones Flyway, entidades y repositorios Spring Data R2DBC, consultas o transacciones reactivas contra MySQL 8. Cubre normalización, índices, atomicidad, bloqueo optimista/pesimista y rendimiento de consultas.
---

# Persistencia con MySQL 8 + Spring Data R2DBC + Flyway

> Stack reactivo (ADR-003). Proyecto en `prueba/`. Criterios obligatorios en `docs/CRITERIOS-REVISION.md` §5.

## Modelado
- Normalizar a 3FN por defecto; desnormalizar solo con razón medible (y documentarla).
- PK `BIGINT AUTO_INCREMENT` (o UUID en `BINARY(16)` si el reto exige ids no adivinables/expuestos). Exponer ids públicos no secuenciales si hay riesgo de enumeración.
- `NOT NULL` por defecto, `CHECK` y `UNIQUE` para reglas de negocio que la BD puede garantizar (la BD es la última línea de defensa ante concurrencia).
- Dinero: `DECIMAL(19,2)` ↔ `BigDecimal`. Estados: `VARCHAR` + enum Java (R2DBC lo guarda como texto por defecto), nunca ordinal.
- Columna `version BIGINT` para bloqueo optimista en agregados que se modifican concurrentemente.
- Auditoría mínima: `creado_en`, `actualizado_en`.
- `ENGINE=InnoDB`, `utf8mb4`.

## Índices
- Índice por cada FK y por cada columna usada en `WHERE`/`ORDER BY` de consultas frecuentes del enunciado.
- Índices compuestos en el orden de selectividad/uso (`(cliente_id, fecha)`); verificar con `EXPLAIN`.
- `UNIQUE` para evitar duplicados de negocio (p.ej. una reserva por asiento/fecha) — resuelve condiciones de carrera sin locks. La violación llega como `DuplicateKeyException` → 409.

## Migraciones Flyway (por JDBC)
- Flyway **no soporta R2DBC**: corre por JDBC al arrancar (`spring.flyway.url=jdbc:mysql://...`, `spring-jdbc` + `mysql-connector-j`). Ya configurado en `prueba/src/main/resources/application.properties`.
- `prueba/src/main/resources/db/migration/V1__crear_tablas.sql`, `V2__indices.sql`, `V3__datos_iniciales.sql`.
- No hay `ddl-auto` en R2DBC: el esquema es exactamente lo que dicen las migraciones; un nombre de columna que no coincide falla en ejecución (`BadSqlGrammarException`), no al arrancar.
- Nunca editar una migración ya aplicada; crear una nueva. Para reiniciar en desarrollo: `docker compose down -v && docker compose up -d`.

## Spring Data R2DBC
- **Criterios obligatorios (§5):** repositories solo acceden a datos; `@Transactional` en el caso de uso; las clases `@Table` nunca salen de `infrastructure/drivenadapters/r2dbc/<agregado>` (el adaptador devuelve dominio vía `XxxPersistenceMapper`); el vacío se resuelve con `switchIfEmpty(Mono.error(...))` en el caso de uso.
```java
@Table("pedido")
record PedidoEntity(@Id Long id, String cliente, BigDecimal total, String estado, @Version Long version) {}

interface PedidoR2dbcRepository extends ReactiveCrudRepository<PedidoEntity, Long> {
  Flux<PedidoEntity> findByCliente(String cliente, Pageable pagina);
}

@Component
final class PedidoPersistenceAdapter implements PedidoRepositoryPort {
  private final PedidoR2dbcRepository repository;
  PedidoPersistenceAdapter(PedidoR2dbcRepository repository) { this.repository = repository; }
  @Override public Mono<Pedido> buscarPorId(Long id) { return repository.findById(id).map(PedidoPersistenceMapper::aDominio); }
  @Override public Mono<Pedido> guardar(Pedido p) {
    return repository.save(PedidoPersistenceMapper.aEntidad(p)).map(PedidoPersistenceMapper::aDominio);
  }
}
```
- **Sin relaciones ni carga perezosa:** R2DBC no mapea `@OneToMany`. Un agregado con hijos se arma en el adaptador con dos consultas (`findById` + `findByPedidoId`) combinadas con `Mono.zip` / `collectList()`, o con una consulta `@Query` con JOIN mapeada a mano.
- **Insert vs update:** `save()` hace INSERT si el `@Id` es `null` y UPDATE si no. Con ids `AUTO_INCREMENT`, insertar con `id = null`. Si el id lo asigna la app (UUID), implementar `Persistable<ID>` con `isNew()`; si no, falla con "Row does not exist".
- Listados siempre paginados (`Pageable` en el método derivado o `LIMIT/OFFSET` en `@Query`) y con límite máximo de tamaño.
- Consultas complejas: `@Query` con parámetros nombrados (`:cliente`) o `DatabaseClient` con `.bind(...)` (nunca concatenar strings → inyección SQL).

## Transacciones y atomicidad
- `@Transactional` en el caso de uso (application) sobre un método que **devuelve `Mono`/`Flux`**: Spring usa el `R2dbcTransactionManager` y la transacción vive mientras dura la suscripción. `readOnly = true` para consultas. Nunca en controller ni repositorio.
- Una operación de negocio = una transacción. No llamar sistemas externos dentro de la transacción (o usar outbox si hay eventos).
- Concurrencia sobre el mismo registro:
  - **Optimista** (`@Version` en la entidad, soportado por R2DBC): bajo contención esperada; `OptimisticLockingFailureException` → 409 o reintento acotado (`retryWhen(Retry.max(3).filter(...))`).
  - **Pesimista**: `@Query("SELECT * FROM cupo WHERE id = :id FOR UPDATE")` dentro de la transacción del caso de uso; transacciones cortas y orden de bloqueo consistente para evitar deadlocks.
  - **Actualización atómica condicional** (la más simple y defendible):
    ```java
    @Modifying
    @Query("UPDATE inventario SET stock = stock - :n WHERE id = :id AND stock >= :n")
    Mono<Integer> descontar(Long id, int n);   // 1 = ok, 0 = sin stock → ReglaNegocioException
    ```
- Aislamiento por defecto del kit: READ COMMITTED (configurado en Docker). Explicar por qué si se cambia.

## Verificación
```bash
docker exec -it pt-mysql mysql -uapp -papp app -e "SELECT * FROM flyway_schema_history"
docker exec -it pt-mysql mysql -uapp -papp app -e "SHOW CREATE TABLE <tabla>\G"
docker exec -it pt-mysql mysql -uapp -papp app -e "EXPLAIN SELECT ..."
```
Ver SQL temporalmente: `logging.level.org.springframework.r2dbc=DEBUG` (quitar antes de entregar).
