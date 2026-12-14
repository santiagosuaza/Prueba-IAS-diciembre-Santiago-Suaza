# ADR-011: La solicitud guarda una foto de la oferta; el estado `VIGENTE`/`VENCIDA` se calcula en cada lectura con el reloj de Bogotá

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: datos

## Problema
Regla 6 (vence a los 10 días calendario; `VENCIDA` pasado el plazo) y regla 8 (los datos del asociado se actualizan). El incidente de las 10:31 mostró un estado `VIGENTE` congelado en una solicitud vencida.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Recalcular la oferta al consultar | Nada que guardar | La oferta cambia si cambian la configuración o el salario |
| 2. Guardar la oferta y el estado | Lectura directa | El estado queda viejo o exige un proceso nocturno |
| 3. Guardar la oferta y `vence`; derivar el estado al leer con un `Clock` inyectado | Oferta fiel a lo entregado; estado siempre correcto; probable con un reloj fijo | La consulta mezcla la oferta de entonces con los datos actuales del asociado |

## Decisión
Opción 3. `vence` = fecha de radicación en America/Bogota + 10 días; `VENCIDA` si la fecha de hoy en Bogotá es posterior a `vence`.

## Qué acepto a cambio
La consulta muestra los datos **actuales** del asociado junto a una oferta calculada con los de la radicación.

## Evidencia
`Solicitud.radicar`, `Solicitud.estadoAl`, tabla `solicitud` (sin columna de estado); pruebas de los bordes (día 21 VIGENTE, día 22 VENCIDA); GET real de SOL-26-003989 (vence 2026-12-11) el 14 → `VENCIDA`.
