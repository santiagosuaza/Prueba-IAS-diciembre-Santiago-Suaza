# ADR-010: Identificadores `SOL-AA-NNNNNN` y `ASO-NNNN` con consecutivos `AUTO_INCREMENT` en MySQL

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: datos

## Problema
El contrato y la semilla usan ids con formato de negocio (`SOL-26-004512`, `ASO-0001`) y hay varias instancias radicando a la vez (hasta 8/s).

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. UUID | Sin coordinación | Rompe el formato del contrato |
| 2. `MAX(id) + 1` | Simple | Carrera entre instancias: ids duplicados |
| 3. Tablas `consecutivo_solicitud` y `consecutivo_asociado` con `AUTO_INCREMENT`; se inserta una fila y se lee el número generado | Atómico entre instancias sin bloqueos de aplicación | Dos tablas técnicas; huecos si hay rollback |

## Decisión
Opción 3: MySQL no tiene secuencias y `AUTO_INCREMENT` es la secuencia atómica disponible. Arrancan después de la semilla (3990 y 6). El año es el de radicación en Bogotá. El consecutivo se pide **después** del cálculo, así un 422 no consume números.

## Qué acepto a cambio
Huecos en la numeración; ids enumerables (mitigado por ADR-007).

## Evidencia
`V1__crear_tablas.sql`, `ConsecutivoAdapter`, `SolicitudId`, `AsociadoId`; primer POST real → `SOL-26-003990` y `ASO-0006`; tras un 422 los consecutivos no cambiaron (conteo en la BD); la carga de 480 POST no produjo ningún 409.
