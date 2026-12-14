# ADR-005: Pagadoras y parámetros del producto en `application.yml`, no en tablas

Estado: aceptada
Fecha y hora: 2026-12-14 08:55
Etiquetas: datos · alcance

## Problema
CRED-201: "dos entidades: asociado y solicitud" y "el Anexo A como configuración (no como tablas)". La semilla del Anexo B trae además cinco pagadoras, y "entidades adicionales" están fuera de alcance.

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Tabla `pagadora` | Integridad referencial | Tercera entidad: prohibida |
| 2. `libranza.pagadoras` en `application.yml`, leídas con `@ConfigurationProperties` detrás de `PagadoraCatalogoPort` | Respeta el enunciado; el dominio no sabe de dónde vienen; se cambia de fuente sin tocar el dominio | Cambiar un convenio exige reiniciar |
| 3. JSON en el classpath | — | Otro formato y otro lector para lo mismo |

## Decisión
Opción 2. Los datos de referencia que cambian poco viven junto a los parámetros del Anexo A. La configuración se valida al arrancar: si falta la tasa de un segmento, la app no arranca.

## Qué acepto a cambio
Sin FK `solicitud.pagadora_id → pagadora`. Una pagadora que no está en el catálogo responde 422 `PAGADORA_SIN_CONVENIO` (ADR-012).

## Evidencia
`application.yml`, `LibranzaProperties`, `LibranzaConfig`, `PagadoraConfiguracionAdapter`; pruebas de `SimuladorLibranzaTest` y `RadicarSolicitudUseCaseTest` (PAG-05 y PAG-99).
