# ADR-015: Seguros como Strategy (`ReglaSeguro`) para extender sin tocar el cálculo

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: arquitectura

## Problema
Regla 3 (seguro de vida deudor obligatorio) y el Anexo E (seguro de desempleo opcional con su propia condición), que CRED-203 pide dejar listo para que un junior lo agregue sin ayuda.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Calcular el seguro de vida directamente en `SimuladorLibranza` | Menos clases hoy | Agregar el desempleo obliga a meter `if` de contrato y elección en el cálculo |
| 2. Interfaz `ReglaSeguro` con una implementación por seguro, inyectadas por Spring como lista | Open/Closed: un seguro nuevo es una clase nueva; el simulador no cambia; guía mecánica para el junior | Una interfaz y una clase más para un solo seguro hoy |

## Decisión
Opción 2.

## Qué acepto a cambio
Una abstracción con una sola implementación mientras no exista el seguro de desempleo.

## Evidencia
`ReglaSeguro`, `SeguroVidaDeudor`, `SimuladorLibranza.calcularSeguros`, `LibranzaConfig`; `COMO-EXTENDER.md`.
