# ADR-007: El aislamiento por agencia se aplica en la consulta SQL y se vuelve a verificar en el dominio; 404 idéntico

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: seguridad · datos

## Problema
Regla 7 ("otra agencia recibe 404"), RNF de aislamiento y el incidente del 1 de diciembre: la autorización solo se aplicaba en el camino que consultaba la BD y una caché la saltó (`POSTMORTEM.md`).

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Buscar por id y comparar la agencia en el controller | Simple | Si algo se pone delante (una caché), se salta el control: exactamente el incidente |
| 2. `WHERE id = ? AND agencia = ?` en el adaptador + `Solicitud.esVisiblePara(analista)` en el caso de uso | La fila ajena nunca sale de la BD; defensa en profundidad; la regla vive en el dominio | Dos puntos que mantener |
| 3. 403 para las ajenas | Distingue "prohibido" de "no existe" | Revela que el id existe; el enunciado pide 404 |

## Decisión
Opción 2. La agencia sale del token, nunca de la petición. Id inexistente, ajeno o mal formado responden el mismo 404 con el mismo cuerpo.

## Qué acepto a cambio
Los ids son secuenciales y adivinables (R8); la protección real es el filtro por agencia, no ocultar el id.

## Evidencia
`SolicitudR2dbcRepository.findByIdAndAgencia`, `ConsultarSolicitudUseCase`, `Solicitud.esVisiblePara`; prueba del Gherkin 4; curl: AG-07 sobre SOL-26-003989, sobre SOL-26-999999 y sobre `abc` → tres cuerpos 404 idénticos (`diff` sin diferencias).
