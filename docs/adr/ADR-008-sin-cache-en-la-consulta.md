# ADR-008: Sin caché ni Redis en la consulta (decisión de no hacer)

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: rendimiento · seguridad · alcance

## Problema
GET p95 < 150 ms y "datos personales ni en logs ni en cachés". La caché del 1 de diciembre causó la fuga entre agencias y llevó el heap al 93 %.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Caché en memoria | Latencia mínima | Crece con el tráfico, guarda datos personales y congela el estado |
| 2. Redis con llave `(agencia, id)` y TTL | Compartida entre instancias y acotada | Datos personales en la caché (choca con el RNF), un componente más, invalidación del estado |
| 3. Sin caché: lectura por PK + agencia y asociado por PK | Simple; cumple el RNF de datos; el estado siempre al día | Cada GET va a la BD |

## Decisión
Opción 3, condicionada a medir: si la medición la contradice, se aplica la ruta segura de `POSTMORTEM.md` §7.

## Qué acepto a cambio
Más carga sobre la BD en el pico.

## Evidencia
Medición del GET a 8/s: 240 peticiones, 100 % 200, **p95 20,0 ms** frente a la meta de 150 ms (`docs/evidencia/rendimiento-get.txt`). Sin caché, la meta se cumple con holgura.
