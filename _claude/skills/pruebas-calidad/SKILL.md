---
name: pruebas-calidad
description: Usar al escribir o ejecutar pruebas (unitarias, de controllers WebFlux, de concurrencia) y al definir criterios de aceptación verificables en el proyecto Spring Boot reactivo (Gradle + WebFlux + R2DBC). Incluye StepVerifier, WebTestClient, convenciones y cobertura.
---

# Pruebas y calidad (stack reactivo)

> **Estilo adoptado (ADR-001, actualizado por ADR-002 y ADR-003): manda sobre el resto de este skill.**
> Pruebas **unitarias** sin contexto Spring ni BD, al estilo del proyecto de referencia `937-ohi_arl_cuentasmedicas-ms`:
> - Casos de uso: `@ExtendWith(MockitoExtension.class)`, `@Mock` puertos (que devuelven `Mono`/`Flux`), `@InjectMocks`, verificación con **`StepVerifier`** y `verify(..., times(n)/never())`.
> - Controllers: `WebTestClient.bindToController(new XController(casoDeUsoSimulado)).controllerAdvice(new GlobalExceptionHandler()).build()` — sigue siendo `new`, sin `@SpringBootTest` ni `@WebFluxTest`, y además verifica JSON, 400 por Bean Validation y `ProblemDetail`.
> - Adaptadores: `ReactiveCrudRepository` con `mock()`, verificar interacción; `ArgumentCaptor` si importa el contenido.
> - Dominio: pruebas síncronas de creación e invariantes + builders de datos de prueba.
> - Nombres en español con patrón **BDD** `dado<Contexto>_cuando<Accion>_entonces<Resultado>()` + comentarios `// Dado / // Cuando / // Entonces`.
> - Aserciones **significativas**: valores concretos, excepción + mensaje, `verify` con argumentos. Prohibido que una prueba solo tenga `assertNotNull`. Prohibido `.block()` en pruebas salvo justificación (usar `StepVerifier`).
> - Escenarios **feliz, error y borde** por cada regla; `@ParameterizedTest` para límites.
> - Tests **por capa**: dominio, caso de uso, controller, mappers, adaptador de persistencia, `GlobalExceptionHandler`, DTO de entrada (`ignoreUnknown` con `ObjectMapper` plano).
> - Lista completa: `docs/CRITERIOS-REVISION.md` sección 10.
> - No agregar Testcontainers, `@DataR2dbcTest` ni `@SpringBootTest` salvo que Santiago lo pida o el enunciado lo exija.

## Ejecutar (desde `prueba/`)
```powershell
.\gradlew.bat test                                   # todas
.\gradlew.bat test --tests "*ConfirmarPedidoUseCaseTest*"
.\gradlew.bat test --tests "com.ias.prueba.application.usecase.ConfirmarPedidoUseCaseTest.dadoPedidoInexistente_cuandoSeConfirma_entoncesLanzaNoEncontrado"
```
Informe HTML: `prueba/build/reports/tests/test/index.html`.

## Caso de uso con StepVerifier
```java
@ExtendWith(MockitoExtension.class)
class ConfirmarPedidoUseCaseTest {
  @Mock PedidoRepositoryPort pedidos;
  @InjectMocks ConfirmarPedidoUseCase useCase;

  @Test
  void dadoPedidoInexistente_cuandoSeConfirma_entoncesLanzaNoEncontradoYNoGuarda() {
    // Dado
    when(pedidos.buscarPorId(99L)).thenReturn(Mono.empty());
    // Cuando
    var resultado = useCase.ejecutar(99L);
    // Entonces
    StepVerifier.create(resultado)
        .expectErrorMatches(e -> e instanceof NoEncontradoException && e.getMessage().equals("Pedido 99 no existe"))
        .verify();
    verify(pedidos, never()).guardar(any());
  }

  @Test
  void dadoPedidoPendiente_cuandoSeConfirma_entoncesQuedaConfirmadoYSeGuarda() {
    // Dado
    var pedido = PedidoBuilder.unPedido().pendiente().construir();
    when(pedidos.buscarPorId(1L)).thenReturn(Mono.just(pedido));
    when(pedidos.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    // Cuando / Entonces
    StepVerifier.create(useCase.ejecutar(1L))
        .assertNext(p -> assertEquals(EstadoPedido.CONFIRMADO, p.estado()))
        .verifyComplete();
  }
}
```
Ojo: con `Mono` perezoso, si nadie se suscribe (falta `StepVerifier`) la prueba "pasa" sin ejecutar nada.

## Controller con WebTestClient sin contexto
```java
@ExtendWith(MockitoExtension.class)
class PedidoControllerTest {
  @Mock CrearPedidoUseCase crear;
  WebTestClient client;

  @BeforeEach
  void configurar() {
    client = WebTestClient.bindToController(new PedidoController(crear))
        .controllerAdvice(new GlobalExceptionHandler())
        .build();
  }

  @Test
  void dadoCantidadNegativa_cuandoSeCreaPedido_entoncesResponde400ConElCampo() {
    // Dado
    var cuerpo = """
        {"cliente":"ana","cantidad":-1,"campoDesconocido":"x"}""";
    // Cuando / Entonces
    client.post().uri("/pedidos").contentType(MediaType.APPLICATION_JSON).bodyValue(cuerpo)
        .exchange()
        .expectStatus().isBadRequest()
        .expectBody().jsonPath("$.errores[0].campo").isEqualTo("cantidad");
    verify(crear, never()).ejecutar(any());
  }
}
```
Cubre: código HTTP, `Location`, cuerpo JSON, 400 por validación, `ignoreUnknown` y el `ProblemDetail` del handler.

## Convenciones
- Un concepto por prueba. Datos de prueba con builders (`PedidoBuilder.unPedido().conCantidad(0).construir()`) en `src/test`.
- `@ParameterizedTest` + `@CsvSource` para tablas de casos de reglas de negocio (bordes: 0, negativo, límite exacto, límite+1).
- `Flux`: `StepVerifier.create(flux).expectNextCount(3).verifyComplete()` o `.recordWith(ArrayList::new)...consumeRecordedWith(...)`.
- Errores esperados: `expectErrorMatches(...)` o `expectError(Tipo.class)` + mensaje; nunca solo `expectError()`.

## Concurrencia
La garantía real está en la BD (`UPDATE … WHERE`, `UNIQUE`, `@Version`), así que se demuestra con:
- Prueba unitaria del caso de uso: cuando el puerto devuelve `Mono.just(0)` (0 filas afectadas) o `Mono.error(new OptimisticLockingFailureException(...))`, el caso de uso emite la excepción de negocio / 409 esperada.
- Prueba manual con la app arriba: N peticiones simultáneas y verificar el invariante en MySQL.
  ```powershell
  1..20 | ForEach-Object -Parallel { curl.exe -s -o NUL -w "%{http_code}`n" -X POST http://localhost:8080/pedidos -H "Content-Type: application/json" -d '{"productoId":1,"cantidad":1}' } -ThrottleLimit 20
  docker exec pt-mysql mysql -uapp -papp app -e "SELECT stock FROM inventario WHERE id=1"
  ```
  (`ForEach-Object -Parallel` requiere PowerShell 7; en Git Bash: `for i in $(seq 20); do curl ... & done; wait`.) Guardar la evidencia en `docs/EVIDENCIA-PRUEBAS.md`.

## Calidad
- `.\gradlew.bat build` debe quedar en verde antes de cada commit relevante y antes de entregar. Mostrar la salida real.
- Cobertura (opcional, si sobra tiempo): plugin `jacoco` de Gradle; priorizar dominio y casos de uso, no getters.
- Criterios de aceptación en el README en formato Dado/Cuando/Entonces, enlazados a las pruebas que los verifican.
