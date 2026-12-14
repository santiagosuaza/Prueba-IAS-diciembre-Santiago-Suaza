# ADR-013: Lo que se decide no hacer (incluida la pantalla CRED-202)

Estado: aceptada
Fecha y hora: 2026-12-14 09:10
Etiquetas: alcance

## Problema
120 minutos de reloj con la prioridad CRED-201 → CRED-203 → CRED-202 ("si debes recortar, recorta desde el final").

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Hacer los tres tickets a medias | Todo "tocado" | Nada terminado ni probado |
| 2. Cerrar CRED-201 y CRED-203 con pruebas y medición, y recortar CRED-202 | Lo prioritario queda completo, probado y documentado | No hay pantalla |

## Decisión
Opción 2, confirmada por Santiago a las 09:10: **solo back-end**. No se hace:

| Qué | Cómo se haría |
|---|---|
| CRED-202, pantalla | Una página HTML + JS sin framework servida por Spring (mismo origen, sin CORS); `<label>` en cada campo; plazo con `<input type="number" min=12 max=72>`; montos normalizados quitando `$`, espacios y puntos; errores del 400 junto al campo con `aria-describedby` y una región `aria-live`; token y datos **solo en memoria** (nada en `localStorage`/`sessionStorage`); «Nueva atención» y 5 min de inactividad hacen `form.reset()` y borran variables; documento y celular enmascarados; `npx @axe-core/cli` como revisión automática |
| Seguro de desempleo | Solo la guía `COMO-EXTENDER.md` (lo pide CRED-203) |
| Caché o Redis | ADR-008 |
| Login e IdP | ADR-006 |
| Integración con MySQL y cadena de seguridad en pruebas | ADR-001 (R5) |
| Listados, paginación, RabbitMQ | Fuera de alcance del enunciado |

## Qué acepto a cambio
Sin evidencia de WCAG 2.2 AA, LCP ni limpieza del equipo compartido (R16).

## Evidencia
`BITACORA.md` (lo que faltó y cómo lo haría); T-10 de `docs/PLAN.md`.
