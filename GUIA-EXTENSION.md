# GUIA-EXTENSION.md — Agregar `GET /asegurados/{asegurado}/reembolsos`

Guía para un desarrollador recién vinculado. Al terminar, el servicio devuelve la **lista paginada de los reembolsos de un asegurado**, como pide el enunciado (§5.3). Este endpoint **no está implementado**: esta guía es el plan para hacerlo sin ayuda.

Tiempo estimado: 1 a 2 horas. Todas las rutas son relativas a `prueba/src/main/java/com/ias/prueba/` (código) y `prueba/src/test/java/com/ias/prueba/` (pruebas), salvo que se indique otra cosa.

## 1. Qué pide el negocio y cómo se traduce

| Regla | Cómo se traduce en el código |
|---|---|
| "la lista paginada de los reembolsos de un asegurado" | `GET /asegurados/{asegurado}/reembolsos?pagina=0&tamano=20`. `pagina` empieza en 0 (por defecto 0). `tamano` va de 1 a 50 (por defecto 20). Orden: el más reciente primero (`id` descendente). |
| Acceso igual al de `GET /reembolsos/{reembolso}` (4.2): "el asegurado dueño, los auditores médicos y operaciones" | El asegurado solo puede pedir **su** lista. Si pide la de otro: **404** (igual que el GET individual, supuesto S-09: no revela qué asegurados existen). Auditor y operaciones pueden pedir cualquiera. Sin `X-Usuario` o mal formado: **401**. |
| Datos sensibles (§6): diagnóstico solo para auditor y dueño; documento y cuenta enmascarados | La lista **no** incluye diagnóstico, documento ni cuenta (minimización, Ley 1581). Para verlos se usa el GET individual, que ya aplica las reglas. |
| Asegurado inexistente | **404** `ASEGURADO_NO_ENCONTRADO`. |
| `pagina` negativa o `tamano` fuera de 1..50 | **400** con `errores[].campo`, el mismo formato que ya usa `TecnicoExceptionHandler`. |
| Volumen (§6): 4,2 M reembolsos y +1,6 M por año | Consulta por `asegurado` con un índice `(asegurado, id)` nuevo (migración V4). Nunca una función sobre la columna (lección del [INCIDENTE.md](INCIDENTE.md)). |

Respuesta (JSON en snake_case, como el resto del contrato):

```json
{
  "contenido": [
    {"reembolso": "RE-7103", "fecha_servicio": "2026-10-28", "fecha_radicacion": "2026-11-05",
     "cups": "883512", "valor_pagado": 1200000, "decision": "aprobado",
     "valor_a_pagar": 704000, "estado": "pago_en_proceso"}
  ],
  "pagina": 0,
  "tamano": 1,
  "total_elementos": 2,
  "total_paginas": 2
}
```

## 2. Ejemplo numérico verificable (con los datos de 4.1)

La migración `V3__reembolsos_de_ejemplo.sql` carga, para **R-201**, dos reembolsos: RE-7102 y RE-7103.

| Petición | Cálculo | Resultado esperado |
|---|---|---|
| `GET /asegurados/R-201/reembolsos?pagina=0&tamano=1` con `X-Usuario: asegurado:R-201` | total = 2; total_paginas = ⌈2 ÷ 1⌉ = 2; desplazamiento = 0 × 1 = 0; orden `id` descendente → 7103, 7102 | `contenido` = [RE-7103: valor_pagado 1.200.000, valor_a_pagar 704.000], `total_elementos` 2, `total_paginas` 2 |
| Igual, `pagina=1` | desplazamiento = 1 × 1 = 1 | `contenido` = [RE-7102: valor_pagado 250.000, valor_a_pagar 0, `cerrado_sin_pago`] |
| `pagina=0&tamano=20` | ⌈2 ÷ 20⌉ = 1 | los dos, RE-7103 primero; `total_paginas` 1 |
| `pagina=5&tamano=20` | desplazamiento 100 > 2 | `contenido` vacío, `total_elementos` 2 (no es error) |
| `GET /asegurados/R-201/reembolsos` con `X-Usuario: asegurado:R-202` | dueño distinto | **404** |
| `GET /asegurados/R-203/reembolsos` con `X-Usuario: operaciones:OP-02` | R-203 tiene RE-7106 y RE-7108 | 200, RE-7108 primero, sin diagnóstico |
| `tamano=51` | fuera de 1..50 | **400**, `errores[0].campo = "tamano"` |

Valores de RE-7102 y RE-7103 tomados del oráculo de `docs/ANALISIS.md` §4.1 y de `EvaluadorRadicacionTest`. Ojo: el procesador de pagos (`banco.modo: simulado`) cambia `pago_en_proceso` a `pagado` a los pocos segundos de arrancar la app. Si RE-7103 sale `pagado`, es correcto.

## 3. Por qué es fácil en este diseño

- **Arquitectura hexagonal por agregado** (DECISIONES D-18): el reembolso ya tiene su puerto `domain/model/reembolso/gateways/ReembolsoRepository.java`, su adaptador `infrastructure/drivenadapters/r2dbc/reembolso/ReembolsoPersistenceAdapter.java` y su controller. Solo se agrega un método a cada pieza.
- **La identidad ya llega resuelta:** `infrastructure/security/UsuarioArgumentResolver.java` convierte `X-Usuario` en un `Usuario` (o un 401) si el endpoint lo declara como **primer parámetro**. Está registrado en `infrastructure/config/WebConfig.java`.
- **Las reglas de acceso viven en el dominio** (`domain/model/usuario/Usuario.java`): se agrega una más al lado de `exigirPuedeConsultar`.
- **Los errores ya están mapeados:** `NoEncontradoException` → 404 (`NegocioExceptionHandler`) y la validación de parámetros → 400 (`TecnicoExceptionHandler`, `HandlerMethodValidationException`, D-22). No hay que tocar los manejadores.

## 4. Pasos

Después de cada paso, desde `prueba/`: `.\gradlew.bat compileJava` (o `compileTestJava` en el paso de pruebas). Debe terminar en `BUILD SUCCESSFUL`.

### Paso 1. Registrar la decisión

En [DECISIONES.md](DECISIONES.md) agrega una entrada `D-xx Lista paginada de reembolsos por asegurado` con la plantilla: alternativas (paginación por `LIMIT/OFFSET` frente a por cursor `id < :ultimo`), decisión y por qué. Recomendación: `LIMIT/OFFSET`, porque un asegurado tiene pocos reembolsos (4,2 M ÷ 310.000 ≈ 14 en promedio) y la app necesita saltar a una página.

### Paso 2. Dominio: la página y la regla de acceso

Nuevo archivo `domain/model/comun/Pagina.java`:

```java
package com.ias.prueba.domain.model.comun;

import java.util.List;
import java.util.Objects;

/** Una página de resultados. pagina empieza en 0. */
public record Pagina<T>(List<T> contenido, int pagina, int tamano, long totalElementos) {

    public Pagina {
        contenido = List.copyOf(Objects.requireNonNull(contenido, "contenido"));
    }

    public int totalPaginas() {
        return (int) ((totalElementos + tamano - 1) / tamano);   // ⌈total ÷ tamaño⌉
    }
}
```

En `domain/model/usuario/Usuario.java`, al lado de `exigirPuedeConsultar`:

```java
/** GET /asegurados/{asegurado}/reembolsos: auditor y operaciones ven todos; un asegurado solo los suyos (S-09). */
public void exigirPuedeListar(String codigoAsegurado) {
    if (rol == Rol.ASEGURADO && !codigo.equals(codigoAsegurado)) {
        throw new NoEncontradoException("ASEGURADO_NO_ENCONTRADO", "El asegurado no existe");
    }
}
```

En el puerto `domain/model/reembolso/gateways/ReembolsoRepository.java`:

```java
/** Reembolsos del asegurado, el más reciente primero. */
Flux<Reembolso> buscarPorAsegurado(String codigoAsegurado, int pagina, int tamano);

Mono<Long> contarPorAsegurado(String codigoAsegurado);
```

### Paso 3. Persistencia y migración

Nueva migración `prueba/src/main/resources/db/migration/V4__indice_reembolso_asegurado.sql` (**nunca** edites V1 a V3: Flyway falla al validar el checksum):

```sql
-- GET /asegurados/{asegurado}/reembolsos: filtra por asegurado y ordena por id sin filesort
CREATE INDEX idx_reembolso_asegurado_id ON reembolso (asegurado, id);
```

En `infrastructure/drivenadapters/r2dbc/reembolso/ReembolsoR2dbcRepository.java`:

```java
@Query("SELECT * FROM reembolso WHERE asegurado = :asegurado ORDER BY id DESC LIMIT :tamano OFFSET :desplazamiento")
Flux<ReembolsoEntity> buscarPorAsegurado(String asegurado, int tamano, long desplazamiento);

Mono<Long> countByAsegurado(String asegurado);
```

En `ReembolsoPersistenceAdapter.java`:

```java
@Override
public Flux<Reembolso> buscarPorAsegurado(String codigoAsegurado, int pagina, int tamano) {
    long desplazamiento = (long) pagina * tamano;
    return repositorio.buscarPorAsegurado(codigoAsegurado, tamano, desplazamiento)
            .map(ReembolsoPersistenceMapper::aDominio);
}

@Override
public Mono<Long> contarPorAsegurado(String codigoAsegurado) {
    return repositorio.countByAsegurado(codigoAsegurado);
}
```

### Paso 4. Caso de uso

Nuevo archivo `application/usecase/reembolso/ListarReembolsosAseguradoUseCase.java`:

```java
@Service
public class ListarReembolsosAseguradoUseCase {

    private final AseguradoRepository asegurados;
    private final ReembolsoRepository reembolsos;

    public ListarReembolsosAseguradoUseCase(AseguradoRepository asegurados, ReembolsoRepository reembolsos) {
        this.asegurados = asegurados;
        this.reembolsos = reembolsos;
    }

    @Transactional(readOnly = true)
    public Mono<Pagina<Reembolso>> ejecutar(Usuario usuario, String codigoAsegurado, int pagina, int tamano) {
        return Mono.fromRunnable(() -> usuario.exigirPuedeListar(codigoAsegurado))
                .then(Mono.defer(() -> asegurados.buscar(codigoAsegurado)))
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "ASEGURADO_NO_ENCONTRADO", "El asegurado no existe")))
                .flatMap(asegurado -> Mono.zip(
                        reembolsos.buscarPorAsegurado(codigoAsegurado, pagina, tamano).collectList(),
                        reembolsos.contarPorAsegurado(codigoAsegurado)))
                .map(t -> new Pagina<>(t.getT1(), pagina, tamano, t.getT2()));
    }
}
```

Mismo patrón que `ConsultarReembolsoUseCase`: primero la regla de acceso, luego los datos.

### Paso 5. REST: DTO, mapper y controller

En `infrastructure/entrypoints/web/reembolso/dto/out/` crea dos records con `@JsonProperty` explícito en cada campo (D-17; sin él, `WebTestClient.bindToController` no usa snake_case):

- `ResumenReembolsoResponse(reembolso, fecha_servicio, fecha_radicacion, cups, valor_pagado, decision, valor_a_pagar, estado)`.
- `PaginaReembolsosResponse(contenido, pagina, tamano, total_elementos, total_paginas)`.

En `infrastructure/entrypoints/web/reembolso/mapper/` crea `ResumenReembolsoRestMapper` (clase `final`, métodos estáticos, sin lógica de negocio):

```java
public static ResumenReembolsoResponse aResumen(Reembolso r) {
    return new ResumenReembolsoResponse(r.codigo(), r.solicitud().fechaServicio(), r.fechaRadicacion(),
            r.solicitud().cups(), r.solicitud().valorPagado(), CodigoEnum.codigo(r.decision()),
            r.liquidacion().map(Liquidacion::valorAPagar).orElse(null), CodigoEnum.codigo(r.estado()));
}

public static PaginaReembolsosResponse aPagina(Pagina<Reembolso> p) {
    return new PaginaReembolsosResponse(p.contenido().stream().map(ResumenReembolsoRestMapper::aResumen).toList(),
            p.pagina(), p.tamano(), p.totalElementos(), p.totalPaginas());
}
```

Nuevo controller `infrastructure/entrypoints/web/reembolso/ReembolsosAseguradoController.java` (otro controller y no un método más en `ReembolsoController`, porque la ruta base es `/asegurados`):

```java
@RestController
@RequestMapping("/asegurados")
public class ReembolsosAseguradoController {

    private final ListarReembolsosAseguradoUseCase listar;

    public ReembolsosAseguradoController(ListarReembolsosAseguradoUseCase listar) {
        this.listar = listar;
    }

    @GetMapping("/{asegurado}/reembolsos")
    public Mono<ResponseEntity<PaginaReembolsosResponse>> listar(
            Usuario usuario,                                            // SIEMPRE primero: el 401 gana al 400
            @PathVariable("asegurado") String asegurado,
            @RequestParam(name = "pagina", defaultValue = "0") @Min(0) int pagina,
            @RequestParam(name = "tamano", defaultValue = "20") @Min(1) @Max(50) int tamano) {
        return Mono.just(usuario)
                .flatMap(quien -> listar.ejecutar(quien, asegurado, pagina, tamano))
                .map(ResumenReembolsoRestMapper::aPagina)
                .map(ResponseEntity::ok);
    }
}
```

### Paso 6. Pruebas (una clase por capa, nombres `dado_cuando_entonces`)

| Archivo nuevo | Qué prueba como mínimo |
|---|---|
| `domain/model/comun/PaginaTest.java` | `totalPaginas`: 2 de tamaño 1 → 2; 2 de tamaño 20 → 1; 0 → 0. |
| `domain/model/usuario/UsuarioTest.java` (agregar) | `exigirPuedeListar`: R-201 sobre R-201 pasa; R-202 sobre R-201 lanza `NoEncontradoException`; auditor y operaciones pasan. |
| `application/usecase/reembolso/ListarReembolsosAseguradoUseCaseTest.java` | Con Mockito y `StepVerifier`: R-201 página 0 tamaño 1 → `contenido` RE-7103 y total 2; asegurado ajeno → error sin llamar a `reembolsos`; asegurado inexistente → `ASEGURADO_NO_ENCONTRADO`. |
| `infrastructure/entrypoints/web/reembolso/ReembolsosAseguradoControllerTest.java` | Con `WebTestClient.bindToController(...)`, `.argumentResolvers(c -> c.addCustomResolver(new UsuarioArgumentResolver()))` y los dos `controllerAdvice`, igual que en `ReembolsoControllerTest.configurar()`: 200 con `$.contenido[0].reembolso = "RE-7103"` y `$.total_paginas = 2`; 401 sin `X-Usuario`; 400 con `tamano=51`; que el JSON **no** tenga `diagnostico`. |
| `infrastructure/drivenadapters/r2dbc/reembolso/ReembolsoPersistenceAdapterTest.java` (agregar) | `buscarPorAsegurado("R-201", 2, 10)` llama al repositorio con desplazamiento 20. |

Usa los fixtures que ya existen en `fixtures/` (`ReembolsoBuilder.unReembolso()`, `SolicitudBuilder.unaSolicitud()`, `AseguradoBuilder`, `Datos41`).

**Pruebas existentes que hay que ajustar:** ninguna debería romperse. Si alguna clase implementa `ReembolsoRepository` a mano (hoy solo `ReembolsoPersistenceAdapter`; las pruebas usan `@Mock`), tendrá que implementar los dos métodos nuevos.

### Paso 7. Verificar

```powershell
cd prueba
.\gradlew.bat build                       # BUILD SUCCESSFUL, todas las pruebas en verde
$env:DB_NAME = "app_t06"                  # una BD de pruebas; no uses "app" para experimentar
.\gradlew.bat bootRun --args=--server.port=8092
```

En otra terminal:

```powershell
curl.exe -s "http://localhost:8092/asegurados/R-201/reembolsos?pagina=0&tamano=1" -H "X-Usuario: asegurado:R-201"
curl.exe -s -o NUL -w "%{http_code}`n" "http://localhost:8092/asegurados/R-201/reembolsos" -H "X-Usuario: asegurado:R-202"   # 404
curl.exe -s -o NUL -w "%{http_code}`n" "http://localhost:8092/asegurados/R-201/reembolsos?tamano=51" -H "X-Usuario: auditor:AM-07"   # 400
```

Comprueba que el log de arranque muestre `Migrating schema ... to version "4 - indice reembolso asegurado"` y que `EXPLAIN SELECT * FROM reembolso WHERE asegurado = 'R-201' ORDER BY id DESC LIMIT 1` use `idx_reembolso_asegurado_id` sin `Using filesort`.

Si la BD de pruebas ya tiene radicaciones de otras pruebas, los totales serán mayores que los del ejemplo. Los del §2 son con los datos de 4.1 recién cargados.

Agrega al final la petición a la colección Postman (`postman/reembolsos.postman_collection.json`) y una fila a la tabla de endpoints del [README.md](README.md).

## 5. Errores típicos

| Síntoma | Causa | Solución |
|---|---|---|
| Sin `X-Usuario` responde 400 y no 401 | `Usuario usuario` no es el primer parámetro del método | Moverlo al primer lugar (D-22). |
| El JSON sale con `totalPaginas` en vez de `total_paginas` | Falta `@JsonProperty` en el record | Agregarlo en cada campo (D-17). |
| `FlywayValidateException: checksum mismatch` | Se editó V1, V2 o V3 | Revertir y crear `V4__…`. |
| `@Min`/`@Max` no validan | Se pusieron en un DTO sin `@Valid` o con un import de otro paquete | Usar `jakarta.validation.constraints.Min/Max` directo sobre el parámetro. |
| El auditor ve la lista, pero un asegurado ajeno recibe 200 | Falta `usuario.exigirPuedeListar(...)` o se llamó después de leer los datos | Llamarlo primero, como en el paso 4. |
| Consulta lenta con muchos datos | Falta la migración V4 o la consulta aplica una función sobre `asegurado` | Revisar con `EXPLAIN`; nunca `LOWER()` ni `CONCAT()` sobre la columna. |
| `NoSuchBeanDefinitionException` del caso de uso | Falta `@Service` | Agregarlo; los casos de uso se registran por escaneo de componentes. |
