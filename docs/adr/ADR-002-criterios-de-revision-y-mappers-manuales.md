# ADR-002: Criterios de revisión obligatorios y mappers manuales dedicados

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: arquitectura · operación

## Problema
"Qué se valora: la solución adecuada al contexto (seguridad, rendimiento, mantenibilidad)". Hace falta un estándar verificable de calidad (capas, DTOs, tamaño de métodos, null-safety) y una forma de convertir entre capas.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Criterios en `docs/CRITERIOS-REVISION.md` + mappers manuales (clases `final` con métodos estáticos) | Cada conversión se lee y se explica en una línea; sin procesadores de anotaciones | Más clases pequeñas que escribir |
| 2. MapStruct | Menos código | "Magia" generada que hay que explicar; otra dependencia y otro procesador |
| 3. Checkstyle/PMD para los límites | Medición automática | Tiempo de configuración que no hay |

## Decisión
Opción 1. Límites: método ≤ 30 líneas, complejidad ≤ 6, clase ≤ 10 métodos. DTOs de entrada y salida separados (`dto/in`, `dto/out`) con `@JsonIgnoreProperties(ignoreUnknown = true)`. Se verifican con el agente revisor antes de entregar.

## Qué acepto a cambio
Los límites se revisan a mano, no con una herramienta en CI.

## Evidencia
`docs/CRITERIOS-REVISION.md`; `infrastructure/entrypoints/web/solicitud/mapper/`, `infrastructure/drivenadapters/r2dbc/*/mapper/`; `docs/REVISION.md`.
