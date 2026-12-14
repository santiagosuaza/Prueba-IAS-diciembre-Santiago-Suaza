# ADR-012: Supuestos tomados ante ambigüedades del enunciado

Estado: aceptada
Fecha y hora: 2026-12-14 09:10
Etiquetas: alcance

## Problema
"No se responden preguntas. Decide, registra el supuesto en un ADR y continúa."

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. Detenerse a preguntar | — | No es posible |
| 2. Tomar el supuesto más literal y coherente con los ejemplos, y registrarlo | Avanza; cada supuesto queda aislado y probado | El evaluador puede interpretar distinto algún punto |
| 3. Implementar variantes configurables | Flexible | Complejidad sin requisito |

## Decisión
Opción 2. Supuestos principales (lista completa en `docs/ANALISIS.md` §7):

| # | Supuesto | Por qué |
|---|---|---|
| S-a | La identidad del asociado es tipo + documento | Un mismo número puede existir en CC y CE |
| S-b | Si el asociado existe, se actualizan sus datos laborales **y su contacto** (celular, correo) | El ejemplo de la consulta muestra el celular, que la semilla no trae |
| S-c | Una pagadora que no está en el catálogo → 422 `PAGADORA_SIN_CONVENIO` | No tiene convenio vigente conocido |
| S-d | "Menos de 12 meses completos" = `Period` entre ingreso y fecha de la solicitud en Bogotá; 12 meses exactos ya no sube | Lectura literal de "completos" |
| S-e | Un id mal formado responde 404, no 400 | El enunciado iguala "no existe" y "otra agencia"; no dar pistas |
| S-f | El correo se devuelve sin enmascarar | El contrato solo enmascara documento y celular |
| S-g | Orden de evaluación: rangos → convenio → segmento → capacidad | El rechazo más barato y explicable primero |
| S-h | Exactamente 50 % radica; exactamente 40 % no lleva advertencia | El Anexo A dice "> 50 %" y "> 40 %" |

## Qué acepto a cambio
Cada supuesto está aislado en un método del dominio y fijado por una prueba: es fácil de cambiar.

## Evidencia
`docs/ANALISIS.md` §7; `RadicarSolicitudComando.actualizar`, `PagadoraConfiguracionAdapter`, `DatosLaborales.mesesCompletosAl`, `Compromiso.supera`; pruebas correspondientes.
