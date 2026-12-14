# ADR-017: Paquetes por agregado dentro de cada capa, con los puertos junto a su agregado

Estado: aceptada
Fecha y hora: 2026-12-14 14:50
Etiquetas: arquitectura

## Problema
Con la estructura inicial, `domain/model` tenía 26 clases en un solo paquete, `domain/port` reunía los puertos de todo el dominio y los adaptadores estaban en paquetes planos (`entrypoint/rest`, `persistence`). Para seguir un concepto (asociado, solicitud) había que filtrar por nombre de clase, y el siguiente adaptador de otra tecnología o el seguro del Anexo E harían crecer esos paquetes sin orden.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Mantener paquetes por tipo (`model`, `port`, `persistence`) | Cero cambios; ya revisado | Paquetes grandes; el concepto queda repartido |
| 2. Paquetes por agregado dentro de cada capa: `domain/model/<agregado>` con `gateways/`, `application/usecase/<agregado>`, `entrypoints/web/<agregado>`, `drivenadapters/<tecnología>/<agregado>` | Mismo nombre en cada capa; los puertos junto al modelo que sirven; la separación por tecnología deja sitio a otros adaptadores | Rutas más largas; mover 65 archivos e imports |
| 3. Módulos verticales (`com.ias.prueba.solicitud.{domain,application,infrastructure}`) | Máximo aislamiento por módulo | Excesivo para un solo módulo de negocio; contradice la estructura de capas de `docs/CRITERIOS-REVISION.md` |

## Decisión
Opción 2. Se conservan las tres capas obligatorias (la regla de dependencia no cambia) y dentro de cada una se agrupa por agregado: `libranza`, `seguro`, `solicitud`, `asociado`, `pagadora`, `analista`. Los puertos pasan a `domain/model/<agregado>/gateways`. Los adaptadores se separan en `entrypoints/web` (entrada) y `drivenadapters/r2dbc` y `drivenadapters/configuracion` (salida). El manejo de errores va en `entrypoints/web/error`, porque es transversal a los controllers. Los datos de prueba compartidos van en `fixtures` (test).

## Qué acepto a cambio
Un commit grande de solo movimientos (sin cambio de lógica) y rutas nuevas en los docs. `docs/PLAN.md` y `docs/REVISION.md` citan las rutas anteriores porque registran el estado del momento en que se escribieron.

## Evidencia
Árbol en `prueba/src/main/java/com/ias/prueba`. Las 91 pruebas en verde después del cambio, y una prueba manual con la app levantada: POST 201 con `cuota_total` 724042, GET 200 desde AG-12, 404 desde AG-07 y 401 sin token.
