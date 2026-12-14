# ADR-009: Aritmética en `BigDecimal`, redondeo `HALF_UP` a peso entero por componente y compromiso comparado de forma exacta

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: datos

## Problema
Regla 4 ("todo en pesos enteros") y regla 5 (límite legal y umbral de alerta). El ejemplo del Anexo C fija los resultados esperados, pero no la regla de redondeo.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. `double` y `Math.round` | Corto | Errores binarios con dinero |
| 2. `BigDecimal` (`DECIMAL128`), cada componente a `setScale(0, HALF_UP)`; el límite se compara en enteros (`descuentos + cuota_total > salario × límite`) y el compromiso se muestra con 4 decimales | Exacto; reproduce el ejemplo | Más verboso |
| 3. Truncar (`DOWN`) | — | Sin base para elegirlo; favorece siempre a una parte |

## Decisión
Opción 2. Reproduce el Anexo C: 717.042,37 → 717.042; seguro 7.000; total 724.042; total a pagar 26.065.512; 0,398581 → 0,3986. El límite se compara sin redondear: 50 % exacto radica (con `COMPROMISO_ALTO`) y 50 % + 1 peso se rechaza.

## Qué acepto a cambio
Si la cooperativa redondea distinto (por ejemplo, el total y no cada componente) puede haber 1 peso de diferencia (R13).

## Evidencia
`CuotaFrancesa`, `SeguroVidaDeudor`, `Compromiso`; `SimuladorLibranzaTest` (ejemplo del Anexo C), `CompromisoTest` (bordes de 40 % y 50 %); POST real: `cuota_total` 724042.
