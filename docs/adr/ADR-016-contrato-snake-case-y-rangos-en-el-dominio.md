# ADR-016: Contrato JSON en snake_case por DTO y rangos del Anexo A validados en el dominio

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: arquitectura

## Problema
El Anexo C usa snake_case (`plazo_meses`, `cuota_total`, `total_a_pagar`) y el 400 debe traer `{campo, motivo}`. Los rangos de monto y plazo están en la configuración (Anexo A).

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. `spring.jackson.property-naming-strategy` global | Una línea | No aplica en `WebTestClient.bindToController`: las pruebas no verían el contrato real |
| 2. `@JsonNaming(SnakeCaseStrategy)` en cada record DTO | El contrato se ve en el DTO y en las pruebas | Una anotación por DTO |
| 3. Rangos con `@Min`/`@Max` fijos | Validación en el borde | Duplican la configuración |
| 4. Rangos en `ParametrosLibranza.validarMontoYPlazo` → `DatoInvalidoException` → 400 con el campo | Una sola fuente: la configuración | Dos orígenes de 400 |

## Decisión
Opciones 2 y 4. Bean Validation cubre la forma (obligatorio, patrón, positivo); el dominio, los límites de negocio configurables. `GlobalExceptionHandler` une ambos en el mismo formato. `totalAPagar` lleva `@JsonProperty("total_a_pagar")` porque `SnakeCaseStrategy` lo convierte en `total_apagar`.

## Qué acepto a cambio
Una anotación por DTO y una excepción puntual (`total_a_pagar`) que hay que recordar.

## Evidencia
`dto/in`, `dto/out`, `GlobalExceptionHandler`, `ErroresValidacion`; `SolicitudControllerTest`, `ParametrosLibranzaTest`; POST real con `total_a_pagar`.
