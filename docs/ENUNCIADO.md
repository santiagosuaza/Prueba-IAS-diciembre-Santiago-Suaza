# Prueba técnica — Desarrollador de Software (back-end) — DS-BE-20261119-a8nv

## 1. Antes de empezar

- Tienes 120 minutos desde que abres este documento. Registra en DECISIONES.md la hora de inicio, la hora en que terminaste la Parte 1 y la hora de fin.
- Lee todo el enunciado antes de empezar. Las tres partes son obligatorias.
- Tiempo sugerido: Parte 1 30 min · Parte 2 25 min · Parte 3 20 min · DECISIONES.md 12 min.
- Si el tiempo no alcanza, trabaja en este orden: Parte 1, Parte 2, Parte 3. Entrega lo que tengas y explica en DECISIONES.md qué faltó y cómo lo resolverías.
- No se espera: interfaz gráfica; despliegue en la nube; integración con proveedores reales de autenticación; más endpoints, pantallas o entidades de los indicados.
- Si algo es ambiguo, no preguntes: decide, documenta el supuesto en DECISIONES.md y sigue.
- Se valora la solución más adecuada para el contexto descrito: rendimiento, seguridad, mantenibilidad y buenas prácticas. Que funcione no basta.

## 2. Contexto de negocio

Pulso Seguros de Salud vende planes de salud voluntarios, esencial y plus, a 310.000 asegurados en Colombia. Cuando un asegurado se atiende fuera de la red, paga el servicio y luego pide el reembolso desde la app: carga la factura electrónica y sus datos, la compañía decide si la cubre, liquida el deducible y el coaseguro y le transfiere el valor a su cuenta por medio del Banco Cordillera.

El jueves 1 de octubre de 2026, después de un correo masivo que invitaba a radicar las facturas pendientes, la radicación colapsó desde las 10:00. A las 14:30 se desactivó en la app y al día siguiente aparecieron 37 reembolsos pagados dos veces. En diciembre se espera casi el doble del tráfico de ese día.

## 3. Objetivo

Construir el servicio de reembolsos que reemplazará el componente actual: recibe la radicación desde la app, decide la cobertura con las reglas de la compañía, liquida el deducible y el coaseguro, paga una sola vez por medio del Banco Cordillera, permite al auditor médico resolver los casos en revisión y permite consultar el estado, también en las jornadas de diciembre. Lo mantendrán desarrolladores recién vinculados.

## 4. Datos iniciales y glosario

Estos son los únicos insumos de la prueba. No necesitas buscar información externa.

### 4.1 Datos de ejemplo

Asegurados (deducible_consumido corresponde a la vigencia indicada; deducible_consumido_anterior, a la vigencia inmediatamente anterior cuando la póliza se renovó sin interrupción)

| asegurado | documento | nombre | poliza | plan | inicio_vigencia | fin_vigencia | estado | deducible_consumido | deducible_consumido_anterior | cuenta |
|---|---|---|---|---|---|---|---|---|---|---|
| R-201 | CC 1036654128 | Natalia Andrea Gómez Restrepo | PS-44102 | esencial | 2026-03-01 | 2027-02-28 | activo | 150000 | 400000 | ahorros 4521889031 |
| R-202 | CC 71789345 | Hernán Darío Zapata Vélez | PS-44310 | plus | 2026-10-01 | 2027-09-30 | activo | 0 | 200000 | corriente 0187334520 |
| R-203 | CC 1017245890 | Carolina Mejía Arango | PS-45021 | esencial | 2026-06-15 | 2027-06-14 | activo | 380000 | | ahorros 3009126684 |
| R-204 | CC 43567812 | Luz Elena Cardona Ortiz | PS-43876 | plus | 2025-12-01 | 2026-11-30 | activo | 200000 | 120000 | ahorros 7720045193 |
| R-205 | CC 1128440391 | Mateo Alejandro Ruiz Sánchez | PS-42990 | esencial | 2025-08-01 | 2026-07-31 | vencido | 380000 | | ahorros 1290377418 |
| R-206 | CC 1000378452 | Isabela Torres Quintero | PS-45330 | plus | 2026-09-01 | 2027-08-31 | activo | 0 | | ahorros 5603318827 |

Tarifario de reembolso (valor máximo por unidad)

| cups | descripcion | tipo_servicio | tarifa_unidad |
|---|---|---|---|
| 890202 | Consulta de primera vez por medicina especializada | consulta_especialista | 180000 |
| 890302 | Consulta de control por medicina especializada | consulta_especialista | 140000 |
| 883512 | Resonancia magnética de rodilla | imagenologia | 950000 |
| 881332 | Ecografía de abdomen total | imagenologia | 220000 |
| 903895 | Perfil lipídico | laboratorio | 85000 |
| 931000 | Sesión de terapia física integral | terapia | 70000 |

Reembolsos radicados (el CUFE aparece abreviado a 16 caracteres)

| reembolso | asegurado | cufe | nit_prestador | cups | cantidad | diagnostico | fecha_servicio | fecha_factura | fecha_radicacion | valor_pagado |
|---|---|---|---|---|---|---|---|---|---|---|
| RE-7101 | R-205 | 9c41e07ab2d3f518 | 900412563-1 | 890302 | 1 | I10 | 2026-07-15 | 2026-07-15 | 2026-10-02 | 160000 |
| RE-7102 | R-201 | 4fa2b9d01c7e6a33 | 901118274-5 | 890202 | 1 | M54.5 | 2026-10-20 | 2026-10-20 | 2026-11-03 | 250000 |
| RE-7103 | R-201 | b7e05c19d4a28f60 | 830097145-2 | 883512 | 1 | M23.2 | 2026-10-28 | 2026-10-29 | 2026-11-05 | 1200000 |
| RE-7104 | R-204 | 0d93a6f2e81b4c75 | 900861320-8 | 931000 | 4 | M75.1 | 2026-11-04 | 2026-11-04 | 2026-11-09 | 280000 |
| RE-7105 | R-202 | e2c8417b06f9d3a1 | 901230456-3 | 881332 | 1 | K80.2 | 2026-09-22 | 2026-10-05 | 2026-11-10 | 300000 |
| RE-7106 | R-203 | 5a1fd86c3e20b947 | 900155782-0 | 903895 | 1 | E78.0 | 2026-08-10 | 2026-11-02 | 2026-11-12 | 95000 |
| RE-7107 | R-206 | c63b2e94f7a0185d | 830114906-4 | 871121 | 1 | J18.9 | 2026-11-08 | 2026-11-08 | 2026-11-13 | 180000 |
| RE-7108 | R-203 | 7f08d5b1a4c9e236 | 900861320-8 | 931000 | 3 | M54.2 | 2026-11-06 | 2026-11-06 | 2026-11-16 | 210000 |

Registros y métricas del componente actual el jueves 2026-10-01 (hora de Bogotá; las seis últimas líneas son del día siguiente):

```text
07:00:02 INFO   reembolsos v1.9.4 en servicio: 4 pods, pool de 15 conexiones por pod; base de 8 vCPU que admite 100 conexiones
07:00:03 INFO   flujo de radicación: busca la factura repetida, valida plazo y cobertura, liquida, guarda, envía la transferencia al banco y confirma
07:00:03 INFO   la Idempotency-Key hacia el banco se genera en cada intento de envío
08:00:05 METRIC radicaciones_s=0.5 p95_ms=850 errores=0.0%
08:00:05 METRIC db.cpu=22% db.conexiones=12/100 db.lecturas_logicas_s=2.1M banco.p50_ms=690 banco.errores=1.9%
08:30:00 INFO   comunicaciones envía el correo «radica tus facturas pendientes» a 310.000 asegurados
09:00:05 METRIC radicaciones_s=1.6 p95_ms=2900 errores=0.4%
09:00:05 METRIC db.cpu=71% db.conexiones=39/100 db.lecturas_logicas_s=6.8M banco.p50_ms=700
09:12:40 WARN   consulta lenta 1840 ms: factura repetida WHERE LOWER(cufe) = LOWER(:cufe) filas_leidas=4180212
09:30:00 INFO   la app publica la versión 5.2: envía en paralelo las facturas que el asegurado carga juntas
10:00:05 METRIC radicaciones_s=2.9 p95_ms=8400 errores=7.8%
10:00:05 METRIC db.cpu=99% db.cola_cpu=31 db.conexiones=60/100 pool.espera_conexion_p95_ms=2600
10:06:31 ERROR  radicación asegurado=R-88412 consulta cancelada a los 10000 ms (factura repetida); transacción revertida
10:15:00 INFO   operación escala el servicio de 4 a 10 pods
10:40:12 INFO   dba crea el índice idx_reembolso_cufe sobre reembolsos(cufe)
11:00:05 METRIC radicaciones_s=3.4 p95_ms=11800 errores=21.3%
11:00:05 METRIC pods=10 cpu_pod=9% heap=47% db.cpu=100% db.cola_cpu=74 db.conexiones=100/100 conexiones_rechazadas=2210
11:05:47 WARN   consulta lenta 2950 ms: factura repetida WHERE LOWER(cufe) = LOWER(:cufe) filas_leidas=4183390 plan=TABLE ACCESS FULL
11:20:00 INFO   operación solicita subir la base de 8 a 16 vCPU (queda aplicado a las 13:00)
11:31:02 WARN   app gc pausa=160ms heap=51%
11:42:18 ERROR  radicación asegurado=R-90127 consulta cancelada a los 10000 ms después de enviar la transferencia al banco; transacción revertida
11:42:25 INFO   la app reintenta la radicación de R-90127 (mismo Idempotency-Key)
12:00:05 METRIC banco.p50_ms=710 banco.p99_ms=5800 banco.errores=2.0% banco.429=0.0%
12:00:05 METRIC radicaciones_s=3.1 p95_ms=12400 errores=24.6% reintentos_app_s=1.2
12:30:05 METRIC liquidacion.p95_ms=6 deducible.filas_leidas_p95=1
13:00:00 INFO   base escalada a 16 vCPU
13:00:05 METRIC radicaciones_s=3.7 p95_ms=7900 errores=11.2% db.cpu=96% db.cola_cpu=22
13:30:05 METRIC radicaciones_s=3.9 p95_ms=9600 errores=16.4% db.cpu=100% reintentos_app_s=1.5
13:45:10 WARN   app gc pausa=150ms heap=49%
14:00:05 METRIC banco.p50_ms=700 banco.p99_ms=5900 banco.errores=2.1% banco.429=0.0%
14:30:00 INFO   operación desactiva la radicación en la app
15:00:05 METRIC radicaciones_s=0.1 p95_ms=640 errores=0.0% db.cpu=7%
15:00:05 METRIC db.conexiones=6/100 db.lecturas_logicas_s=0.4M
16:20:44 WARN   consulta lenta 1210 ms: factura repetida WHERE LOWER(cufe) = LOWER(:cufe) filas_leidas=4186004
2026-10-02 07:00:00 INFO   se reactiva la radicación; la app envía 9.412 radicaciones pendientes (mismo Idempotency-Key)
2026-10-02 08:10:00 ERROR  conciliación bancaria: 37 reembolsos con dos transferencias exitosas
2026-10-02 08:10:00 INFO   en los 37 casos el primer intento envió la transferencia y la transacción se revirtió; el reintento la envió de nuevo con otra Idempotency-Key
2026-10-02 08:12:00 INFO   el 1 de octubre el banco respondió 503 o no respondió a 212 envíos; 31 de esas transferencias sí quedaron creadas
2026-10-02 09:00:05 METRIC radicaciones_s=2.2 p95_ms=6100 errores=4.9% db.cpu=88%
2026-10-02 09:30:00 INFO   la tabla reembolsos crece cerca de 1,6 millones de filas por año; el 18 % de los CUFE está guardado en mayúsculas
```

### 4.2 Contrato de API o sistema bajo prueba

Servicio a construir (autenticación simulada: cada petición trae el encabezado X-Usuario con rol y código, por ejemplo asegurado:R-201, auditor:AM-07 u operaciones:OP-02):

- POST /reembolsos. Cuerpo: asegurado, cufe, nit_prestador, cups, cantidad, diagnostico (CIE-10), fecha_servicio, fecha_factura, valor_pagado. Encabezado Idempotency-Key. Respuesta: reembolso, decision (aprobado, negado o en_revision), motivo, valor_reconocido, deducible_aplicado, coaseguro, valor_a_pagar y estado. Solo el asegurado, para sí mismo.
- GET /reembolsos/{reembolso}. Datos del reembolso, de la liquidación y del pago. El asegurado dueño, los auditores médicos y operaciones.
- POST /reembolsos/{reembolso}/revision. Cuerpo: decision (aprobar o negar), valor_reconocido (no mayor al valor pagado) y motivo. Resuelve un reembolso en_revision; si se aprueba, se liquida y se paga. Solo los auditores médicos.

La app espera la respuesta 5 s; si no la recibe, guarda la radicación y la reenvía con el mismo Idempotency-Key cada vez que el asegurado la abre, hasta 7 días después. Cuando el asegurado carga varias facturas juntas, la app las envía en paralelo.

Banco Cordillera, API de pagos (sistema externo; simúlalo):

- POST /pagos/v2/transferencias {referencia_cliente, cuenta_destino, tipo_cuenta, documento_titular, valor}, encabezado opcional Idempotency-Key → 202 {id_transferencia, estado: en_proceso} | 422 {motivo: referencia_repetida | datos_invalidos}. La referencia_cliente tiene máximo 20 caracteres alfanuméricos sin guiones. El banco rechaza una referencia repetida y recuerda la Idempotency-Key solo durante las 24 horas siguientes al primer envío.
- GET /pagos/v2/transferencias?referencia_cliente={referencia} → 200 [transferencias de cualquier fecha con estado en_proceso, exitosa o rechazada y motivo cuenta_inexistente | titular_no_coincide | cuenta_embargada] (lista vacía si no hay).
- Las transferencias recibidas después de las 15:00 o en día no hábil se procesan el siguiente día hábil; una transferencia puede quedar en_proceso hasta 3 días hábiles.
- Mantenimiento los domingos de 02:00 a 04:00: responde 503 a todo.
- Comportamiento medido: p50 700 ms, p99 6 s; cerca del 2 % de las llamadas responde 503 o no responde en 15 s, y en parte de esos casos la transferencia sí quedó creada. Admite como máximo 5 peticiones por segundo por cliente, sumando todas las operaciones; por encima responde 429.

### 4.3 Glosario del dominio

- Reembolso: devolución al asegurado de lo que pagó a un prestador fuera de la red de la compañía.
- CUFE: código único de la factura electrónica, 96 caracteres hexadecimales. La app lo lee del código QR en minúsculas; cuando el asegurado lo digita suele quedar en mayúsculas. Dos CUFE iguales sin distinguir mayúsculas son la misma factura, y una factura se reembolsa una sola vez: el segundo intento se rechaza sin registrarlo e indica el reembolso existente.
- Plazo de radicación: 90 días calendario contados desde la fecha de servicio. Fuera de ese plazo el reembolso se niega.
- Vigencia: se cubre el servicio cuya fecha está dentro de la vigencia del asegurado (inicio y fin incluidos) o de la vigencia inmediatamente anterior si la póliza se renovó sin interrupción, aunque hoy la póliza esté vencida.
- Coberturas por plan: esencial cubre consulta_especialista, laboratorio e imagenologia; plus cubre además terapia. Un servicio no cubierto por el plan se niega.
- Valor reconocido: el menor entre el valor pagado y la tarifa_unidad del tarifario multiplicada por la cantidad. Si el CUPS no está en el tarifario, el reembolso queda en_revision y el auditor médico fija el valor reconocido.
- Deducible: valor anual que asume el asegurado antes del coaseguro, por año de vigencia: esencial 400.000 y plus 200.000. Se aplica al valor reconocido hasta agotar el saldo (deducible anual menos deducible consumido) del año de vigencia en que cae la fecha de servicio, y lo aplicado se suma a ese consumido, que nunca supera el deducible anual.
- Coaseguro: porcentaje que asume el asegurado sobre el valor reconocido menos el deducible aplicado: esencial 20 %, plus 10 %.
- Valor a pagar: valor reconocido menos deducible aplicado menos coaseguro. Cada valor se redondea al peso más cercano. Si el valor a pagar es cero, el reembolso queda cerrado_sin_pago.
- Estados: negado, en_revision, cerrado_sin_pago, pago_en_proceso, pagado, pago_rechazado.
- Auditor médico: médico de la compañía que revisa los reembolsos y su soporte clínico. CUPS: código del procedimiento. CIE-10: código del diagnóstico.


## 5. Lo que debes resolver

### 5.1 Parte 1: Servicio y modelo de datos (30 min)

Construir desde cero el servicio con los 3 endpoints y las 3 entidades descritos, con sus reglas de negocio y pruebas unitarias.

Las entidades son Asegurado, Tarifa y Reembolso; carga los datos de 4.1. La radicación valida factura repetida, plazo, vigencia y cobertura del plan, y liquida valor reconocido, deducible, coaseguro y valor a pagar. Las pruebas unitarias reproducen los 8 reembolsos de 4.1 en el orden de la tabla, como si se radicaran en su fecha_radicacion, y los rechazos (entre ellos, el CUFE de RE-7103 radicado otra vez en mayúsculas). Aquí el reembolso aprobado puede quedar sin pagar.

Entregables de esta parte: código del servicio, pruebas unitarias, README.md.

### 5.2 Parte 2: Integración resiliente y seguridad (25 min)

Integrar el servicio con el sistema externo descrito (que puede fallar o responder lento), garantizar idempotencia, proteger los datos sensibles y agregar una prueba de contrato.

Al aprobar un reembolso con valor a pagar, el servicio envía la transferencia al Banco Cordillera y la concilia hasta su estado final. Los reenvíos de la app y las radicaciones simultáneas del mismo asegurado no deben duplicar pagos ni aplicar el deducible de más. Protege el diagnóstico, el documento y la cuenta según la sección 6 y aplica el acceso de 4.2. Agrega una prueba de contrato del consumo de la API de pagos.

Entregables de esta parte: código de la integración, prueba de contrato.

### 5.3 Parte 3: Diagnóstico, riesgos y extensión (20 min)

Analizar el incidente descrito con sus logs y métricas, llegar a la causa raíz y reflejar la prevención en tu solución; registrar los riesgos técnicos, medir el endpoint más exigido y dejar una guía para que un desarrollador junior extienda el servicio.

Con los registros del 1 de octubre (4.1), llega a la causa raíz, documenta las hipótesis descartadas y muestra cómo tu servicio lo previene. Mide el endpoint más exigido con los volúmenes de la sección 6. En GUIA-EXTENSION.md explica a un desarrollador recién vinculado cómo agregar GET /asegurados/{asegurado}/reembolsos, la lista paginada de los reembolsos de un asegurado.

Entregables de esta parte: INCIDENTE.md, RIESGOS.md, GUIA-EXTENSION.md.


## 6. Requisitos no funcionales y restricciones

- POST /reembolsos y POST de revisión: p95 de 3 s. GET: p95 de 300 ms.
- Volumen: día normal, 4.000 radicaciones con pico de 0,6 por segundo. En diciembre, cuando los asegurados radican para su declaración de renta, se proyecta un pico de 6 radicaciones por segundo durante 3 horas. El histórico tiene 4,2 millones de reembolsos.
- Un reembolso se paga como máximo una vez. Un pago duplicado casi nunca se recupera.
- El deducible aplicado de un año de vigencia nunca supera el deducible anual y cada peso se aplica una sola vez.
- Datos sensibles (Ley 1581 de 2012; Resolución 1995 de 1999): el diagnóstico solo lo ven el auditor médico y el asegurado dueño; operaciones ve el reembolso sin diagnóstico, con el documento y la cuenta enmascarados (últimos 4 dígitos). Ni el diagnóstico, ni el documento completo, ni la cuenta aparecen en los registros.
- Si el banco no está disponible, el reembolso se decide igual y queda en pago_en_proceso.

## 7. Verificación y calidad

Tu entrega debe incluir pruebas automatizadas que se ejecuten con un solo comando documentado en el README, y al menos una verificación no funcional: una prueba de carga ligera o un presupuesto de rendimiento medido sobre el endpoint más exigido. Indica en DECISIONES.md qué probaste, qué no y por qué.

## 8. Registro de decisiones

DECISIONES.md es obligatorio y se evalúa tanto como la solución. Registra cada decisión que tomes, no solo las grandes: tecnología, arquitectura, patrones, diseño, datos, seguridad, rendimiento, pruebas y lo que decidiste no hacer. Para cada una explica qué alternativas consideraste y por qué elegiste la tuya en este contexto. En la sustentación tendrás que defender cada decisión registrada.

```markdown
# Registro de decisiones — DS-BE-20261119-a8nv
Inicio: <hora> · Fin de la Parte 1: <hora> · Fin: <hora>

## Supuestos
| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|

## Decisiones
### D-01 <Título corto>
- **Tema:** stack | arquitectura | patrón | diseño | datos | seguridad | rendimiento | pruebas | operación | proceso | otro
- **Contexto:** qué problema o restricción obliga a decidir.
- **Alternativas consideradas:** al menos dos, con pros y contras en este contexto.
- **Decisión:** qué elegí.
- **Por qué:** la razón determinante, con datos del enunciado si aplica.
- **Consecuencias y trade-offs:** qué gano, qué sacrifico, qué deuda acepto.
- **Dónde se ve:** archivo, componente, commit o artefacto.

(Una entrada por cada decisión: no solo las grandes. Incluye lo que decidiste no hacer.)

## Lo que dejé fuera y por qué

## Si tuviera más tiempo
```

## 9. Uso de IA

Puedes usar asistentes de IA durante la prueba. No necesitas entregar tus conversaciones con la IA.
Ten presente que la evaluación no termina con la entrega. En una sustentación de 30 minutos, sin asistencia de IA, tendrás que:
- explicar tu solución de memoria y recorrerla sin ayuda;
- defender cada decisión de DECISIONES.md y las alternativas que descartaste;
- adaptar tu solución en vivo a un cambio que se te planteará;
- responder por cualquier parte de lo que entregaste.

Lo que no puedas explicar o defender en la sustentación no cuenta como evidencia, aunque esté en la entrega. Usa la IA como apoyo, pero toma tú cada decisión y asegúrate de entender todo lo que entregas.

## 10. Criterio de completitud

Tu prueba está completa cuando se cumple todo lo siguiente:
- Parte 1: Los 3 endpoints responden según las reglas de negocio y sus pruebas unitarias pasan con un solo comando.
- Parte 2: La integración maneja fallas y reintentos sin duplicar operaciones, los datos sensibles están protegidos y la prueba de contrato pasa.
- Parte 3: INCIDENTE.md tiene causa raíz con evidencia, RIESGOS.md tiene probabilidad, impacto y mitigación, y GUIA-EXTENSION.md permite agregar un endpoint sin ayuda.
- DECISIONES.md registra cada decisión con sus alternativas y las tres horas.

Una parte incompleta se evalúa por lo que muestra; lo que no alcanzaste a hacer se explorará en la sustentación.

## 11. Entrega

Entrega un repositorio Git con commits pequeños y descriptivos (la historia de commits se revisa) y un README con los comandos para instalar, ejecutar y probar.

Archivos obligatorios:
- `README.md`
- `DECISIONES.md`
- `INCIDENTE.md`
- `RIESGOS.md`
- `GUIA-EXTENSION.md`
