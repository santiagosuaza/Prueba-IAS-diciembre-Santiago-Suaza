# Análisis del reto DS-BE-20261119-a8nv: servicio de reembolsos de Pulso Seguros de Salud

Inicio del reto: **2026-12-14 19:37** (hora de Bogotá). El enunciado da 120 min, así que el límite es **21:37**.

## 1. Contexto de negocio
Pulso Seguros de Salud vende planes voluntarios **esencial** y **plus** a 310.000 asegurados. Cuando un asegurado se atiende fuera de la red, paga el servicio y luego pide desde la app el **reembolso**. La compañía decide si lo cubre, liquida el deducible y el coaseguro y transfiere el valor por medio del **Banco Cordillera**.
El 1 de octubre de 2026 la radicación colapsó y **37 reembolsos se pagaron dos veces**, algo que casi nunca se recupera. En diciembre se espera el doble del tráfico de ese día (pico de 6 radicaciones/s durante 3 h).
El servicio nuevo tiene que decidir y liquidar bien, **pagar una sola vez** aunque haya reintentos y paralelismo, proteger datos de salud (Ley 1581/2012, Res. 1995/1999) y aguantar diciembre. Lo mantendrán desarrolladores recién vinculados.

## 2. Glosario (como lo usa el enunciado)
| Término | Significado |
|---|---|
| Reembolso | Devolución al asegurado de lo que pagó a un prestador fuera de la red. Código `RE-####`. |
| Asegurado | Titular de la póliza (`R-201`…), con documento, plan, vigencia, deducible consumido y cuenta. |
| Tarifa / tarifario | Valor máximo por unidad (`tarifa_unidad`) de un CUPS, con su `tipo_servicio`. |
| CUFE | Código único de la factura electrónica: 96 hexadecimales. Dos CUFE iguales sin distinguir mayúsculas son la misma factura. |
| CUPS | Código del procedimiento. |
| CIE-10 | Código del diagnóstico. Es un **dato sensible**. |
| Plazo de radicación | 90 días calendario desde la `fecha_servicio`. |
| Vigencia | Rango [inicio, fin] de la póliza. También cuenta la vigencia anterior si la póliza se renovó sin interrupción. |
| Valor reconocido | min(valor_pagado, tarifa_unidad × cantidad), o el que fije el auditor. |
| Deducible | Valor anual a cargo del asegurado por año de vigencia: esencial 400.000, plus 200.000. |
| Coaseguro | Porcentaje sobre (reconocido − deducible): esencial 20 %, plus 10 %. |
| Valor a pagar | reconocido − deducible − coaseguro, redondeado al peso. |
| Decisión | `aprobado`, `negado`, `en_revision`. |
| Estado | `negado`, `en_revision`, `cerrado_sin_pago`, `pago_en_proceso`, `pagado`, `pago_rechazado`. |
| Auditor médico | Médico de la compañía (`auditor:AM-07`) que resuelve los casos `en_revision`. |
| Operaciones | Rol (`operaciones:OP-02`) que consulta los reembolsos sin ver el diagnóstico. |
| Idempotency-Key | Encabezado que manda la app. Lo repite igual en cada reenvío, hasta 7 días. |
| referencia_cliente | Referencia de la transferencia ante el banco: máximo 20 caracteres alfanuméricos y sin guiones. El banco rechaza una referencia repetida, de cualquier fecha. |

## 3. Requisitos funcionales
| Id | Frase literal del enunciado | Parte |
|---|---|---|
| RF-01 | "POST /reembolsos. Cuerpo: asegurado, cufe, nit_prestador, cups, cantidad, diagnostico (CIE-10), fecha_servicio, fecha_factura, valor_pagado. Encabezado Idempotency-Key. Respuesta: reembolso, decision (aprobado, negado o en_revision), motivo, valor_reconocido, deducible_aplicado, coaseguro, valor_a_pagar y estado. Solo el asegurado, para sí mismo." | 1 |
| RF-02 | "GET /reembolsos/{reembolso}. Datos del reembolso, de la liquidación y del pago. El asegurado dueño, los auditores médicos y operaciones." | 1 |
| RF-03 | "POST /reembolsos/{reembolso}/revision. Cuerpo: decision (aprobar o negar), valor_reconocido (no mayor al valor pagado) y motivo. Resuelve un reembolso en_revision; si se aprueba, se liquida y se paga. Solo los auditores médicos." | 1 y 2 |
| RF-04 | "Las entidades son Asegurado, Tarifa y Reembolso; carga los datos de 4.1." | 1 |
| RF-05 | "La radicación valida factura repetida, plazo, vigencia y cobertura del plan, y liquida valor reconocido, deducible, coaseguro y valor a pagar." | 1 |
| RF-06 | "Las pruebas unitarias reproducen los 8 reembolsos de 4.1 en el orden de la tabla, como si se radicaran en su fecha_radicacion, y los rechazos (entre ellos, el CUFE de RE-7103 radicado otra vez en mayúsculas)." | 1 |
| RF-07 | "Al aprobar un reembolso con valor a pagar, el servicio envía la transferencia al Banco Cordillera y la concilia hasta su estado final." | 2 |
| RF-08 | "Los reenvíos de la app y las radicaciones simultáneas del mismo asegurado no deben duplicar pagos ni aplicar el deducible de más." | 2 |
| RF-09 | "Protege el diagnóstico, el documento y la cuenta según la sección 6 y aplica el acceso de 4.2." | 2 |
| RF-10 | "Agrega una prueba de contrato del consumo de la API de pagos." | 2 |
| RF-11 | "Con los registros del 1 de octubre (4.1), llega a la causa raíz, documenta las hipótesis descartadas y muestra cómo tu servicio lo previene." (INCIDENTE.md) | 3 |
| RF-12 | "registrar los riesgos técnicos" (RIESGOS.md con probabilidad, impacto y mitigación) | 3 |
| RF-13 | "Mide el endpoint más exigido con los volúmenes de la sección 6." | 3 |
| RF-14 | "En GUIA-EXTENSION.md explica a un desarrollador recién vinculado cómo agregar GET /asegurados/{asegurado}/reembolsos, la lista paginada de los reembolsos de un asegurado." | 3 |
| RF-15 | "DECISIONES.md es obligatorio [...] Registra en DECISIONES.md la hora de inicio, la hora en que terminaste la Parte 1 y la hora de fin." | todas |
| RF-16 | "pruebas automatizadas que se ejecuten con un solo comando documentado en el README" | todas |

## 4. Reglas de negocio (con ejemplo de entrada y salida)
Orden de evaluación al radicar (supuesto S-03): **autorización → idempotencia → factura repetida → plazo → vigencia → tarifa (CUPS en el tarifario) → cobertura del plan → liquidación**.

| Id | Regla | Ejemplo de entrada | Salida esperada |
|---|---|---|---|
| RN-01 | **Factura repetida.** El CUFE se compara sin distinguir mayúsculas. El segundo intento se rechaza **sin registrarlo** e indica el reembolso existente. | Después de los 8 de 4.1, R-201 radica `cufe=B7E05C19D4A28F60` con otra Idempotency-Key | **409**, `ProblemDetail` con `reembolso_existente: "RE-7103"`. No se crea fila y el deducible de R-201 no cambia. |
| RN-02 | **Plazo.** Si pasan más de 90 días calendario entre `fecha_servicio` y la fecha de radicación, se niega. El día 90 todavía está en plazo. | RE-7106: servicio 2026-08-10, radicado 2026-11-12 (94 días) | `negado`, motivo `fuera_de_plazo`. Borde: servicio 2026-08-10 radicado 2026-11-08 (90 días) pasa; radicado 2026-11-09 (91 días) se niega. |
| RN-03 | **Vigencia.** Se cubre si la fecha de servicio está en [inicio, fin] de la vigencia actual, o en la vigencia anterior [inicio−1 año, inicio−1 día] cuando la póliza se renovó sin interrupción (`deducible_consumido_anterior` informado), aunque hoy esté vencida. | RE-7105: R-202, servicio 2026-09-22, vigencia actual desde 2026-10-01, con anterior | Cubierto en la vigencia **anterior**. Negativo: R-203 (sin vigencia anterior), servicio 2026-06-10 → `negado`, `fuera_de_vigencia`. |
| RN-04 | **Cobertura por plan.** esencial cubre consulta_especialista, laboratorio e imagenologia; plus cubre además terapia. | RE-7108: R-203 esencial, CUPS 931000 (terapia) | `negado`, motivo `servicio_no_cubierto`. |
| RN-05 | **CUPS fuera del tarifario.** El reembolso queda `en_revision` y el auditor fija el valor reconocido. | RE-7107: CUPS 871121 | decision `en_revision`, estado `en_revision`, motivo `cups_sin_tarifa`, valores de liquidación `null`. |
| RN-06 | **Valor reconocido** = min(valor_pagado, tarifa_unidad × cantidad). | RE-7104: 4 × 70.000 = 280.000, pagado 280.000 | 280.000 |
| RN-07 | **Deducible.** Se aplica min(reconocido, saldo), con saldo = anual − consumido **del año de vigencia en que cae la fecha de servicio**. Lo aplicado se suma a ese consumido, que nunca supera el anual. | RE-7105: plus, servicio en vigencia anterior, consumido_anterior 200.000 | saldo 0, deducible 0 (no se toma el consumido actual, que es 0). |
| RN-08 | **Coaseguro** = redondear((reconocido − deducible) × %plan): esencial 20 %, plus 10 %. | RE-7103: (950.000 − 70.000) × 20 % | 176.000 |
| RN-09 | **Valor a pagar** = reconocido − deducible − coaseguro. Cada valor se redondea al peso más cercano (HALF_UP). Si da 0, el estado es `cerrado_sin_pago`. | RE-7102: reconocido 180.000, saldo 250.000 | deducible 180.000, coaseguro 0, a pagar 0, `cerrado_sin_pago`. |
| RN-10 | **Estados.** Aprobado con valor > 0 queda `pago_en_proceso`; con 0, `cerrado_sin_pago`; negado, `negado`; CUPS sin tarifa, `en_revision`. `pago_en_proceso` pasa a `pagado` (transferencia exitosa) o a `pago_rechazado` (rechazada o datos_invalidos). | RE-7103 aprobado con 704.000 | `pago_en_proceso`, y luego `pagado` cuando el banco reporta `exitosa`. |
| RN-11 | **Acceso (4.2).** POST: solo el rol `asegurado` y para sí mismo. GET: el asegurado dueño, `auditor` y `operaciones`. Revisión: solo `auditor`. | `X-Usuario: asegurado:R-202` radica con `asegurado=R-201` | **403**. Sin encabezado o con formato inválido: **401**. Un asegurado que consulta un reembolso ajeno recibe **404** (ADR-011). |
| RN-12 | **Datos sensibles.** El diagnóstico solo lo ven el auditor y el asegurado dueño. El documento y la cuenta salen **siempre** enmascarados (últimos 4 dígitos). Ninguno de los tres aparece en los logs. | GET RE-7102 con `operaciones:OP-02` | Sin `diagnostico`, `documento: "******4128"`, `cuenta_destino: "******9031"`. Con `auditor:AM-07` se ve `diagnostico: "M54.5"`. |
| RN-13 | **Revisión.** Solo sobre un reembolso `en_revision` (si no, 409). `valor_reconocido` es obligatorio al aprobar y debe ser ≤ valor_pagado (si no, 422). Aprobar liquida con RN-07 a RN-09. Negar deja `negado`. | RE-7107, `aprobar`, valor 150.000 | R-206 plus, saldo 200.000: deducible 150.000, coaseguro 0, a pagar 0, `cerrado_sin_pago`. Con valor 200.000 (> 180.000 pagado): **422**. |
| RN-14 | **Idempotencia de la app.** El mismo `Idempotency-Key` del mismo asegurado devuelve el reembolso ya creado, sin crear otro ni volver a aplicar el deducible. Si la misma clave llega con otro CUFE, es un conflicto. | Reenvío de la radicación de RE-7103 con la misma clave | **200** con el mismo cuerpo de RE-7103. La misma clave con otro CUFE: **409**. |
| RN-15 | **Pago único.** `referencia_cliente = "RE" + número` (por ejemplo `RE7103`). Es determinística, alfanumérica y de 20 caracteres o menos, y el banco la rechaza si se repite en cualquier fecha. Se manda también como `Idempotency-Key` hacia el banco. Un reenvío nunca genera una segunda transferencia. | Primer POST al banco: timeout. El siguiente ciclo reenvía | El banco responde 202 (no estaba creada) o 422 `referencia_repetida` (sí lo estaba). En ambos casos se marca enviado y se concilia con GET. |
| RN-16 | **Banco no disponible.** La decisión no depende del banco: el reembolso se decide igual y queda `pago_en_proceso`. | Banco caído (503 o timeout) al radicar RE-7104 | 201 `aprobado`, `pago_en_proceso`. El procesador lo reintenta en el siguiente ciclo. |
| RN-17 | **Conciliación.** El GET por referencia devuelve `exitosa` (→ `pagado`), `rechazada` con motivo (→ `pago_rechazado` y se guarda el motivo) o `en_proceso` (sigue así; puede durar hasta 3 días hábiles). | GET `?referencia_cliente=RE7103` → `[{estado: exitosa}]` | RE-7103 queda `pagado`. |

### 4.1 Oráculo: los 8 reembolsos de 4.1 radicados en orden y en su `fecha_radicacion`
El estado inicial de los asegurados es la tabla de 4.1. El deducible consumido **se acumula** entre reembolsos (RE-7103 depende de RE-7102). En `negado` los cuatro valores son 0; en `en_revision` son `null` (supuesto S-05).

| Reembolso | Asegurado / plan | Días de plazo | Período | Decisión | Motivo | Reconocido | Deducible | Coaseguro | A pagar | Estado |
|---|---|---|---|---|---|---|---|---|---|---|
| RE-7101 | R-205 esencial (vencido) | 79 | actual (2025-08-01..2026-07-31) | aprobado | cubierto | 140.000 (min 160.000; 140.000×1) | 20.000 (saldo 400.000−380.000) | 24.000 (20 % de 120.000) | **96.000** | pago_en_proceso |
| RE-7102 | R-201 esencial | 14 | actual | aprobado | cubierto | 180.000 (min 250.000; 180.000) | 180.000 (saldo 250.000) | 0 | **0** | cerrado_sin_pago |
| RE-7103 | R-201 esencial | 8 | actual | aprobado | cubierto | 950.000 (min 1.200.000; 950.000) | 70.000 (saldo 400.000−330.000) | 176.000 (20 % de 880.000) | **704.000** | pago_en_proceso |
| RE-7104 | R-204 plus | 5 | actual (2025-12-01..2026-11-30) | aprobado | cubierto | 280.000 (4×70.000) | 0 (saldo 200.000−200.000) | 28.000 (10 %) | **252.000** | pago_en_proceso |
| RE-7105 | R-202 plus | 49 | **anterior** (2025-10-01..2026-09-30) | aprobado | cubierto | 220.000 (min 300.000; 220.000) | 0 (saldo anterior 200.000−200.000) | 22.000 (10 %) | **198.000** | pago_en_proceso |
| RE-7106 | R-203 esencial | **94** | — | negado | fuera_de_plazo | 0 | 0 | 0 | 0 | negado |
| RE-7107 | R-206 plus | 5 | actual | en_revision | cups_sin_tarifa | null | null | null | null | en_revision |
| RE-7108 | R-203 esencial | 10 | actual | negado | servicio_no_cubierto | 0 | 0 | 0 | 0 | negado |

Trampas que las pruebas deben cubrir:
- **RE-7101**: la póliza está vencida hoy, pero el servicio cae en su vigencia, así que se cubre.
- **RE-7105**: el deducible es el de la vigencia **anterior**. Si se tomara el actual (consumido 0), el deducible sería 200.000 y el pago 18.000, que es incorrecto.
- **RE-7106**: el plazo se cuenta desde `fecha_servicio`. Desde `fecha_factura` serían 10 días, y eso es incorrecto.
- **RE-7108**: plazo y vigencia están bien; lo que lo niega es el plan.

Deducible consumido después de los 8:

| Asegurado | Consumido inicial | Consumido final |
|---|---|---|
| R-201 | 150.000 | **400.000** (+180.000 +70.000) |
| R-202 | anterior 200.000 / actual 0 | sin cambio |
| R-203 | 380.000 | sin cambio |
| R-204 | 200.000 | sin cambio |
| R-205 | 380.000 | **400.000** |
| R-206 | 0 | sin cambio |

Rechazos (no crean fila ni cambian el deducible):

| Caso | Entrada | Esperado |
|---|---|---|
| CUFE de RE-7103 en mayúsculas | R-201, `B7E05C19D4A28F60`, otra Idempotency-Key, radicado 2026-11-20 | 409, `reembolso_existente: "RE-7103"`, consumido de R-201 sigue en 400.000 |
| Radicar para otro | `X-Usuario: asegurado:R-202`, body `asegurado: R-201` | 403 |
| Rol no permitido | `X-Usuario: auditor:AM-07` en POST /reembolsos | 403 |
| Sin X-Usuario o mal formado (`R-201`, `admin:X`) | — | 401 |
| Sin Idempotency-Key | — | 400 |
| Campo inválido | `cantidad: 0`, `cufe: "xyz"`, `cups: "12"` | 400 con la lista de errores por campo |
| Asegurado inexistente | `asegurado:R-999` para sí mismo | 404 |
| Reenvío con la misma clave | misma Idempotency-Key de RE-7103 | 200, mismo cuerpo, sin fila nueva |

Revisión de RE-7107 (el auditor `AM-07`, radicación 2026-11-13):

| Entrada | Esperado |
|---|---|
| `aprobar`, valor_reconocido 150.000, motivo "pertinente" | 200: aprobado, 150.000 / deducible 150.000 / coaseguro 0 / a pagar 0, `cerrado_sin_pago`. R-206 consumido pasa a 150.000 |
| `negar`, motivo "sin soporte clínico" | 200: negado, valores 0, `negado` |
| `aprobar`, 200.000 (> 180.000 pagado) | 422 |
| sobre RE-7103 (no está en revisión) | 409 |
| `X-Usuario: operaciones:OP-02` | 403 |
| RE-9999 | 404 |

## 5. Requisitos no funcionales
| Id | Requisito | Cómo se atiende (ver PLAN) |
|---|---|---|
| RNF-01 | POST /reembolsos y revisión: p95 3 s; GET: p95 300 ms. | El POST no llama al banco (ADR-005). El CUFE se busca por igualdad con índice UNIQUE (ADR-008) y el GET por PK. |
| RNF-02 | Volumen: 4.000/día con pico de 0,6/s; diciembre, 6/s durante 3 h; histórico de 4,2 M y +1,6 M/año. | Índices sargables y pool acotado. Se mide a 6/s (T-09). |
| RNF-03 | "Un reembolso se paga como máximo una vez." | referencia_cliente determinística + el banco rechaza referencias repetidas + nunca se llama al banco dentro de la transacción (ADR-005, ADR-006). |
| RNF-04 | "El deducible aplicado de un año de vigencia nunca supera el deducible anual y cada peso se aplica una sola vez." | `SELECT … FOR UPDATE` del asegurado + CHECK en la BD + invariante del dominio (ADR-009). |
| RNF-05 | Datos sensibles: diagnóstico, documento y cuenta, en respuestas y logs. | Visibilidad por rol, enmascarado y `toString` enmascarado (ADR-011). |
| RNF-06 | "Si el banco no está disponible, el reembolso se decide igual y queda en pago_en_proceso." | Pago diferido a un procesador programado (ADR-005). |
| RNF-07 | Banco: p99 de 6 s, ~2 % de 503 o timeout de 15 s, **máximo 5 req/s por cliente** contando todas las operaciones, mantenimiento los domingos de 02:00 a 04:00. | Procesador con ritmo ≤ 4 req/s, timeout de 10 s y reintento en el siguiente ciclo. |
| RNF-08 | La app espera 5 s y reenvía con la misma Idempotency-Key hasta 7 días; manda facturas en paralelo. | Idempotencia guardada en la BD **sin TTL** (Redis con 24 h no alcanza, ADR-007); bloqueo por asegurado. |
| RNF-09 | Pruebas con un solo comando y al menos una verificación no funcional. | `.\gradlew.bat test` + medición de carga (T-09). |
| RNF-10 | Mantenible por desarrolladores recién vinculados. | Hexagonal por agregado, reglas como Strategy y GUIA-EXTENSION. |
| RNF-11 | Commits pequeños y descriptivos. | Un commit por tarea. |

## 6. Entregables exactos
- Repositorio Git con commits pequeños y descriptivos.
- En la raíz: `README.md` (instalar, ejecutar, probar con un comando), `DECISIONES.md` (plantilla de la sección 8: Inicio / Fin de la Parte 1 / Fin, Supuestos, D-xx con Tema, Contexto, Alternativas, Decisión, Por qué, Consecuencias, Dónde se ve, "Lo que dejé fuera y por qué", "Si tuviera más tiempo", y qué se probó, qué no y por qué), `INCIDENTE.md`, `RIESGOS.md` (probabilidad, impacto, mitigación), `GUIA-EXTENSION.md`.
- Código del servicio, pruebas unitarias, código de la integración y prueba de contrato de la API de pagos.
- Evidencia de la medición del endpoint más exigido.
- Colección Postman `postman/reembolsos.postman_collection.json` (preferencia de Santiago; sin login, ver ADR-004).

**Ojo con DECISIONES.md:** el enunciado trae su propia plantilla (`D-01…`), y esa manda sobre el formato ADR del kit. Los ADR de `docs/DECISIONES.md` se pasan a esa plantilla en la entrega.

## 7. Ambigüedades y supuestos
| # | Ambigüedad | Supuesto | Por qué | Qué cambia si es falso |
|---|---|---|---|---|
| S-01 | Los CUFE de 4.1 tienen 16 caracteres y el glosario dice 96. | Se aceptan de 16 a 96 hexadecimales (`^[0-9a-fA-F]{16,96}$`) y se guardan en minúsculas. | Así se pueden cargar los datos del reto. | Se cambia a `{96}` en el DTO. |
| S-02 | ¿Qué fecha de radicación se usa? | Se toma del reloj del servidor (`Clock`, America/Bogota) y no viene en el cuerpo. Las pruebas fijan el `Clock` en la fecha de 4.1. | El cliente no puede adelantar el plazo. | Se agrega el campo. |
| S-03 | No se dice el orden de las validaciones. | Repetida → plazo → vigencia → tarifa → cobertura. | Es el orden en que el enunciado las enumera. El plazo y la vigencia no dependen del tarifario. | Cambia el motivo en casos que fallan dos reglas. |
| S-04 | ¿Cuándo hay "renovación sin interrupción"? | Cuando `deducible_consumido_anterior` está informado. Vigencias anuales: anterior = [inicio−1 año, inicio−1 día]. | Así lo dice la nota de la tabla de 4.1. | Se agrega una columna `renovada` y las fechas anteriores. |
| S-05 | Valores de liquidación cuando no hay aprobación. | `negado` → 0; `en_revision` → `null` (aún no se fija). | Un 0 en revisión se leería como "no se paga". | Solo cambia el mapper. |
| S-06 | Formato de `motivo`. | Códigos: `cubierto`, `fuera_de_plazo`, `fuera_de_vigencia`, `servicio_no_cubierto`, `cups_sin_tarifa`. En revisión se guarda el texto del auditor. | Estable para la app y fácil de probar. | Se mapean a texto. |
| S-07 | Reenvío con la misma Idempotency-Key. | 200 con la respuesta original. La misma clave con otro CUFE da 409. La clave se guarda por asegurado. | Es la semántica estándar de idempotencia; la app necesita la respuesta. | — |
| S-08 | ¿Qué ve el dueño y el auditor del documento y la cuenta? | Todos los ven enmascarados (últimos 4 dígitos). | Minimización de datos (Ley 1581); la consulta no necesita el número completo. | Se muestra completo a esos roles. |
| S-09 | Un asegurado consulta un reembolso ajeno. | 404, no 403. | No revela qué códigos `RE-` existen, que son secuenciales. | Cambia a 403. |
| S-10 | Datos de 4.1 en la BD. | Se cargan los asegurados y tarifas tal cual, más los 8 reembolsos **ya liquidados** según el oráculo, con el deducible consumido actualizado. | "carga los datos de 4.1". La app de hoy (2026-12-14) no podría re-radicarlos en su fecha. | Se cargan solo asegurados y tarifas. |
| S-11 | La revisión aprobada, ¿vuelve a validar la cobertura del plan? | No. El auditor decide; el plazo y la vigencia ya se validaron al radicar. | Los casos en revisión no tienen tipo_servicio. | Se agrega una regla. |
| S-12 | Banco: `documento_titular` y `tipo_cuenta`. | Documento sin el tipo (`1036654128`); `tipo_cuenta` = `ahorros` o `corriente`; `valor` entero. | El contrato no da el formato. | Solo cambia el adaptador. |
| S-13 | Banco responde 422 `datos_invalidos`. | `pago_rechazado` con motivo `datos_invalidos`, para gestión manual de operaciones. | Reintentar no lo arregla. | — |
| S-14 | Formato de `X-Usuario`. | `rol:codigo` con rol en {asegurado, auditor, operaciones}. Otro formato o rol: 401. | Ejemplos del enunciado. | — |
| S-15 | Dinero. | Pesos enteros (`DECIMAL(14,0)`, `BigDecimal` con escala 0) y redondeo HALF_UP por componente. | "se redondea al peso más cercano". | — |
| S-16 | Una sola instancia del procesador de pagos. | El ritmo de ≤ 4 req/s vale por instancia. Con varios pods se configura el ritmo por pod (riesgo R5). | 2 h de prueba. | Lock distribuido o rate limiter compartido. |

## 8. Fuera de alcance
- Login o JWT (`POST /auth/login`): el enunciado define autenticación simulada por `X-Usuario` y excluye endpoints extra (ADR-004).
- Endpoints extra, incluido `GET /asegurados/{asegurado}/reembolsos`: solo se documenta en GUIA-EXTENSION.
- Cifrado en reposo de diagnóstico, documento y cuenta: queda como riesgo R6 y "si tuviera más tiempo".
- Redis, RabbitMQ y Resilience4j (ADR-015). Pruebas de integración con BD real o Testcontainers (ADR-001).
- Calendario de días hábiles del banco: el estado `en_proceso` simplemente se sigue conciliando.
- Gestión de cambio de vigencia o renovación de pólizas.

## 9. Mapa de competencias
| Competencia | Evidencia |
|---|---|
| Diseño | Dominio rico y reglas como Strategy (T-03), hexagonal por agregado |
| Datos | Migraciones, UNIQUE de CUFE y de idempotencia, FOR UPDATE, CHECK (T-02, T-04) |
| Integración y resiliencia | Procesador de pagos, referencia determinística, conciliación (T-07), contrato |
| Seguridad | X-Usuario, BOLA, enmascarado, logs (T-01, T-05) |
| Pruebas | Oráculo de 8 casos + rechazos + contrato + carga (T-03…T-09) |
| Riesgo y operación | INCIDENTE (sección 10), RIESGOS, medición |
| Documentación | DECISIONES con la plantilla del enunciado, GUIA-EXTENSION |

## 10. Insumo para INCIDENTE.md (análisis del 1 de octubre)
**Resumen:** la radicación se cayó por saturación de CPU de la BD. La causó una consulta de factura repetida que no puede usar índice (`WHERE LOWER(cufe) = LOWER(:cufe)`): recorre 4,18 M filas en cada radicación. Los 37 pagos dobles los causó **otro defecto** del flujo: la transferencia se enviaba **dentro** de la transacción, antes del commit, con una Idempotency-Key **nueva en cada intento**. Cuando la transacción se revertía después de enviar, el reintento de la app volvía a pagar.

**Línea de tiempo con evidencia**

| Hora | Hecho (log) | Qué demuestra |
|---|---|---|
| 07:00:02 | 4 pods × 15 conexiones; la BD admite 100 | Margen: 60/100 |
| 07:00:03 | "busca la factura repetida, valida…, guarda, envía la transferencia al banco y confirma" | El envío al banco ocurre **antes del commit** |
| 07:00:03 | "la Idempotency-Key hacia el banco se genera en cada intento de envío" | La clave no es estable: el banco no puede deduplicar |
| 08:00 | 0,5/s, db.cpu 22 %, 2,1 M lecturas lógicas/s | Ya se leen ~4 M filas por radicación (2,1 M/s ÷ 0,5/s) |
| 08:30 | Correo a 310.000 asegurados | Detonante del tráfico |
| 09:00 | 1,6/s, db.cpu 71 %, 6,8 M lecturas/s | Las lecturas crecen en proporción a las radicaciones: es un full scan por petición |
| 09:12 | consulta lenta `LOWER(cufe)` filas_leidas=4.180.212 | La consulta culpable |
| 09:30 | app 5.2 envía facturas en paralelo | Más concurrencia por asegurado |
| 10:00 | db.cpu 99 %, cola 31, espera de pool p95 2,6 s, errores 7,8 % | Saturación de la BD |
| 10:15 | 4 → 10 pods | Mitigación equivocada |
| 10:40 | índice `idx_reembolso_cufe(cufe)` | No sirve con `LOWER()` |
| 11:00 | pods cpu 9 %, heap 47 %, db.cpu 100 %, conexiones 100/100, 2.210 rechazadas | La app no es el cuello; 10×15 = 150 > 100 conexiones |
| 11:05 | misma consulta, `plan=TABLE ACCESS FULL` tras el índice | Prueba de que el índice no se usa |
| 11:42:18 | consulta cancelada a los 10 s **después de enviar la transferencia**, transacción revertida | Mecanismo exacto del doble pago |
| 11:42:25 | la app reintenta (misma Idempotency-Key de la app) | La app hizo lo correcto; el servicio no guardó nada y generó otra clave para el banco |
| 12:00 / 14:00 | banco p50 710 ms, errores 2 %, 429 = 0 % | El banco se comportó normal |
| 12:30 | liquidación p95 6 ms, deducible 1 fila | El cálculo no es el problema |
| 13:00 | BD a 16 vCPU: cpu 96 % y luego 100 % a las 13:30 | Escalar vertical solo alivia un rato |
| 15:00 / 16:20 | con 0,1/s la consulta sigue tardando 1,2 s y leyendo 4,18 M filas | El defecto existe aun sin carga |
| 10-02 08:10 | 37 dobles: primer envío + rollback + reintento con otra clave | Confirma el mecanismo |
| 10-02 08:12 | 212 envíos con 503 o sin respuesta; 31 sí se crearon | Riesgo oculto: posibles pagos dados por fallidos que sí salieron. Hay que conciliar por referencia |
| 10-02 09:30 | 18 % de los CUFE en mayúsculas; +1,6 M filas/año | Por eso alguien usó `LOWER()`; la tabla seguirá creciendo |

**Causa raíz, en dos capas:**
1. **Persistencia:** la búsqueda de factura repetida aplica una función sobre la columna, así que no es sargable y hace un full scan de 4,18 M filas. El CUFE no está normalizado al guardar.
2. **Integración:** el efecto externo (la transferencia) ocurre dentro de una transacción que puede revertirse, y la clave de idempotencia cambia en cada intento.

**Hipótesis descartadas:**
- **CPU o memoria de la app:** cpu_pod 9 %, heap 47–51 %, GC de 150–160 ms.
- **Pocos pods:** escalar empeoró todo (2.210 conexiones rechazadas).
- **Falta de CPU en la BD:** con 16 vCPU volvió al 100 %.
- **Falta de índice:** se creó y el plan siguió en FULL.
- **El banco:** latencia y errores normales, 429 en 0 %.
- **La liquidación:** 6 ms.
- **La app 5.2:** amplificó la carga, pero el full scan ya existía a las 08:00.

**Cómo lo previene este servicio:**
- CUFE guardado en minúsculas, `UNIQUE(cufe)` y búsqueda por igualdad (ADR-008).
- El POST no llama al banco: guarda la decisión y el procesador paga después del commit (ADR-005).
- `referencia_cliente` determinística que el banco rechaza si se repite, y conciliación por GET (ADR-006).
- Idempotencia de la app en la BD (ADR-007).
- Pool acotado: pods × pool ≤ 100.
- Migración de los datos existentes: `UPDATE reembolso SET cufe = LOWER(cufe)` antes de crear el UNIQUE, revisando primero los duplicados. Queda en la guía de despliegue y en el riesgo R9.
