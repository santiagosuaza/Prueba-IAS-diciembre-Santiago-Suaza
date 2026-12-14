# Análisis del reto DD-FS-20261211-libz: radicación de crédito de libranza

> Fuente: `docs/ENUNCIADO.md`. Tiempo: **120 minutos de reloj** desde que se abre el enunciado (el enunciado manda sobre las 2 h 15 min de `CLAUDE.md`).
> Inicio supuesto: **2026-12-14 08:45** (Santiago debe confirmarlo), fin: **10:45**.
> Prioridad fijada por el enunciado: **CRED-201, luego CRED-203 y por último CRED-202**. Si hay que recortar, se recorta desde el final.

## 1. Contexto de negocio
La cooperativa Trébol Andino (54 agencias, 310 analistas) radica unas 2.600 libranzas al día, con un pico de 8 por segundo entre las 8 y las 10 a. m. de los primeros días hábiles del mes. El analista, en un **equipo compartido**, calcula la cuota fija del crédito con la tasa del segmento de la pagadora, revisa que el asociado no comprometa más del 50 % de su salario neto y entrega una **preaprobación que vence en 10 días**. El 1 de diciembre una caché del GET dejó ver solicitudes de otras agencias (19 solicitudes expuestas, con notificación por Ley 1581). Hay que reconstruir el corte **sin repetir la fuga**: cada analista ve solo las solicitudes de su agencia y los datos personales no quedan ni en logs ni en cachés.

## 2. Glosario (términos del enunciado, Anexo G)
| Término | Significado en el reto |
|---|---|
| Libranza | Crédito cuya cuota se descuenta de la nómina del asociado |
| Asociado | Persona afiliada. Su documento, contacto y salario son datos personales (Ley 1581) |
| Pagadora | Empresa empleadora con convenio de descuento. **No es una entidad del reto**: es configuración (ver S-01) |
| Convenio vigente | Condición de la pagadora para que se preste a sus empleados |
| Segmento de riesgo | A, B o C. Calificación de la pagadora que define la tasa |
| Tasa mensual vencida (MV) | Interés mensual sobre saldo: A 0,0110 · B 0,0145 · C 0,0185 |
| Sistema francés | Cuota fija de capital e intereses |
| Seguro de vida deudor | Seguro obligatorio, 0,35 por mil mensual sobre el monto |
| Cuota total | Capital e intereses + seguros, en pesos enteros |
| Compromiso | (descuentos vigentes + cuota total) ÷ salario neto |
| Límite legal / umbral de alerta | 0,50 (por encima: 422) / 0,40 (por encima: advertencia `COMPROMISO_ALTO`) |
| Preaprobación | Oferta con vigencia de 10 días calendario: `VIGENTE` o `VENCIDA` |
| Agencia | Oficina del analista (`AG-07`). Frontera de visibilidad de las solicitudes |
| Analista | Usuario con rol `ANALISTA`; pertenece a una sola agencia (claims `sub`, `agencia`, `rol`) |
| Radicar | Registrar la solicitud con su oferta calculada |

## 3. Requisitos funcionales
| Id | Requisito | Cita literal | Ticket |
|---|---|---|---|
| RF-01 | Radicar una solicitud con `POST /solicitudes` (contrato del Anexo C) | "Implementa los dos endpoints del **Anexo C** sobre **dos entidades: asociado y solicitud**" | CRED-201 |
| RF-02 | Consultar una solicitud con `GET /solicitudes/{id}`, con el asociado, documento y celular enmascarados, y estado `VIGENTE` o `VENCIDA` | "200: solicitud completa con asociado; documento "XXXXXX6789" y celular "XXXXXX2210"; estado VIGENTE \| VENCIDA" | CRED-201 |
| RF-03 | Cargar la semilla del Anexo B y leer los parámetros del Anexo A como configuración | "Usa el Anexo B como semilla y el Anexo A como configuración (no como tablas)" | CRED-201 |
| RF-04 | Actualizar el asociado existente | "Si el documento del asociado ya existe, se actualizan sus datos laborales con los enviados" | CRED-201 |
| RF-05 | Autenticar con un token firmado localmente | "Bearer firmado localmente. Claims: sub (analista), agencia, rol = ANALISTA" · "Token firmado emitido localmente con analista, agencia y rol `ANALISTA`" | CRED-201 |
| RF-06 | Pruebas del servidor ejecutables con un comando y `README.md` | "instalar, ejecutar y **probar con un solo comando**" | CRED-201 |
| RF-07 | Escribir el postmortem del 1 de diciembre | "`POSTMORTEM.md`: Qué pasó, para quién y cuánto duró; causa raíz y capa; evidencia citada por hora…; hipótesis que descartaste…; acciones…; y cómo cumplir la petición de las 15:40 sin reabrir la fuga" | CRED-203 |
| RF-08 | Matriz de riesgos del corte | "`MATRIZ-RIESGOS.md`: Riesgos técnicos de **tu** corte, en una matriz probabilidad × impacto, cada uno con su mitigación y su responsable (rol)" | CRED-203 |
| RF-09 | Guía para extender | "`COMO-EXTENDER.md`: Instrucciones para que un desarrollador junior agregue, sin ayuda, el seguro de desempleo opcional del Anexo E" | CRED-203 |
| RF-10 | Pantalla «Radicar libranza» (**recortada: solo back-end, ADR-013**) | "Formulario con los datos del asociado, los laborales y la solicitud (monto y plazo)…" | CRED-202 |
| RF-11 | Registro de decisiones y bitácora | "`docs/adr/`: un archivo por decisión… con la plantilla del Anexo F" · "`BITACORA.md`: tres horas: inicio, cierre de CRED-201 y fin" | Transversal |
| RF-12 | Verificación mínima | "pruebas automatizadas con un solo comando, una medición de rendimiento del endpoint más exigido y una revisión automática de accesibilidad. En un ADR indica qué probaste, qué no y por qué" | Transversal |

## 4. Reglas de negocio (con ejemplo de entrada y salida)
Fecha de referencia de los ejemplos: **2026-12-11** (la que da `vence: 2026-12-21` en el Anexo C), salvo que se indique otra.

| Id | Regla (fuente) | Ejemplo de entrada | Salida esperada |
|---|---|---|---|
| RN-01 | Solo se presta si la pagadora tiene convenio vigente ("Solo se presta a asociados cuya pagadora tiene convenio vigente"; código `PAGADORA_SIN_CONVENIO`) | `pagadora_id: PAG-05` (convenio_vigente false) | 422 `{codigo: PAGADORA_SIN_CONVENIO}`, no se guarda nada |
| RN-02 | Monto entre 1.000.000 y 80.000.000, plazo entre 12 y 72 meses (Anexo A) | `monto: 900000` · `plazo_meses: 73` | 400 con `errores: [{campo: "monto", motivo: …}]` · `[{campo: "plazo_meses", …}]` |
| RN-03 | Con menos de 12 meses completos en la pagadora a la fecha de la solicitud se usa el segmento siguiente (A → B, B → C) (regla 2) | ASO-0002: PAG-01 (A), ingreso 2026-03-15, fecha 2026-12-14 = 8 meses | `segmento_aplicado: B`, `tasa_mensual: 0.0145` |
| RN-04 | Un segmento C que deba subir no se financia (regla 2) | ASO-0005: PAG-03 (C), ingreso 2026-09-01 (3 meses) | 422 `SEGMENTO_NO_FINANCIABLE`, no se guarda nada |
| RN-05 | Cuota fija francesa: `monto × i × (1+i)^n ÷ ((1+i)^n − 1)` redondeada a peso entero con HALF_UP (regla 1 y 4; S-04) | 20.000.000 · i = 0,0145 · n = 36 | (1,0145)^36 = 1,6790895 → 717.042,37 → `cuota_capital_interes: 717042` |
| RN-06 | Seguro de vida deudor obligatorio: monto × 0,35 / 1000, entero HALF_UP (regla 3) | monto 20.000.000 | `seguros: {VIDA_DEUDOR: 7000}` |
| RN-07 | Cuota total = capital e intereses + seguros, en pesos enteros. Total a pagar = cuota total × plazo (regla 4; S-15) | 717.042 + 7.000 · 36 meses | `cuota_total: 724042`, `total_a_pagar: 26065512` |
| RN-08 | Compromiso = (descuentos + cuota total) ÷ salario neto. **> 0,50**: no se radica. **> 0,40**: se radica con advertencia (regla 5; Anexo A) | (a) ASO-0001: (950.000 + 724.042) / 4.200.000 · (b) ASO-0004, A, 8.000.000 a 12 meses: cuota 715.289 + seguro 2.800, compromiso (400.000 + 718.089) / 2.650.000 · (c) ASO-0003, C, 20.000.000 a 36 meses: (2.300.000 + ≈772.900) / 5.600.000 | (a) `compromiso: 0.3986`, `advertencias: []` · (b) 0,4219, 201 con `["COMPROMISO_ALTO"]` · (c) ≈0,549, 422 `CAPACIDAD_INSUFICIENTE`, no se guarda nada |
| RN-09 | Bordes del compromiso: la comparación es estricta ("> 50 %", "> 40 %") y exacta, sin redondear (S-05) | descuentos + cuota total = exactamente salario × 0,50 | Se radica, con `COMPROMISO_ALTO` |
| RN-10 | La preaprobación vence 10 días calendario después de radicada (fecha en America/Bogota). La consulta muestra `VENCIDA` pasado ese plazo (regla 6; S-07) | Radicada 2026-12-11T23:30-05:00 (04:30Z del 12) · consultas el 2026-12-21 y el 2026-12-22 | `vence: 2026-12-21` · el 21 `VIGENTE`, el 22 `VENCIDA` |
| RN-11 | Un analista que consulta una solicitud de otra agencia recibe 404, igual que si el id no existiera (regla 7) | SOL-26-003989 (AG-12) consultada con token de AG-07 · `GET /solicitudes/SOL-26-999999` | Ambos 404 con el mismo cuerpo |
| RN-12 | Si el documento ya existe, se actualizan sus datos laborales con los enviados (regla 8). También se actualiza el contacto (S-10) | POST con CC 1020456789 y `salario_neto: 4500000` | Responde `asociado_id: ASO-0001`; el asociado queda con salario 4.500.000; no se crea un asociado nuevo |
| RN-13 | Documento y celular se muestran enmascarados: X en todos los caracteres menos los 4 últimos (Anexo C) | documento "1020456789" · celular "3157782210" · documento "998812" | "XXXXXX6789" · "XXXXXX2210" · "XX8812" |
| RN-14 | Identificadores `SOL-AA-NNNNNN` (AA = año de radicación en Bogotá) y `ASO-NNNN`, consecutivos (Anexo B y C; S-08 y S-09) | Primera radicación de 2026 después de la semilla, con un asociado nuevo | `id: SOL-26-003990`, `asociado_id: ASO-0006` |
| RN-15 | Solo el rol `ANALISTA` opera; sin token o con token inválido, 401; con otro rol, 403 (Anexo C) | Sin `Authorization` · token con `rol: AUDITOR` · token sin claim `agencia` | 401 · 403 · 401 |
| RN-16 | Orden de evaluación: validación de forma (400), convenio (RN-01), segmento (RN-03 y RN-04), capacidad (RN-08). Nada se escribe antes de pasar todas las reglas | PAG-05 con compromiso del 70 % | 422 `PAGADORA_SIN_CONVENIO` (la primera regla que falla) |

## 5. Requisitos no funcionales
| Id | Requisito | Meta o detalle | Cómo se atiende |
|---|---|---|---|
| RNF-01 | Rendimiento de la radicación | `POST /solicitudes` con p95 < 300 ms sostenido a 8 solicitudes/s | Sin llamadas remotas; 4 sentencias SQL por PK o índice único; medición con script Node a 8 rps (T-08) |
| RNF-02 | Rendimiento de la consulta | `GET /solicitudes/{id}` con p95 < 150 ms | Lectura por PK + agencia y asociado por PK, **sin caché** (ADR-008) |
| RNF-03 | Datos personales | "Ni en el equipo compartido al terminar la atención, ni en logs ni en cachés" | Logs solo con id, agencia y analista; sin caché; enmascarado en la consulta |
| RNF-04 | Aislamiento | "Cada analista ve solo las solicitudes de su agencia" | `WHERE id = ? AND agencia = ?` + verificación en el dominio (ADR-007) |
| RNF-05 | Identidad | "Token firmado emitido localmente con analista, agencia y rol `ANALISTA`" | JWT HS256 validado localmente (ADR-006) |
| RNF-06 | Verificación mínima | Pruebas con un comando, una medición de rendimiento y una revisión automática de accesibilidad | `.\gradlew.bat test`, script Node de carga, y ADR-014 sobre lo que no se probó |
| RNF-07 | Pantalla | LCP < 2,5 s, Chrome/Edge, WCAG 2.2 AA, operable con teclado | Recortada (ADR-013) |
| RNF-08 | Historia de commits | "pequeña y legible (se revisa)" | Un commit por tarea, Conventional Commits en español |
| RNF-09 | Tecnología | Libre | Stack ya decidido del kit (ADR-003) |
| RNF-10 | Zona horaria | `America/Bogota` (Anexo A) | `Clock` inyectado con zona Bogotá; fechas de negocio en `LocalDate` de Bogotá |

## 6. Entregables exactos (en la raíz del repositorio)
| Entregable | Ticket | Tarea |
|---|---|---|
| Código del servidor + pruebas en `prueba/` | CRED-201 | T-01 a T-06 |
| `README.md`: instalar, ejecutar y probar con un solo comando | CRED-201 | T-09 |
| `BITACORA.md`: tres horas (inicio, cierre de CRED-201, fin), lo que faltó y cómo lo haría | Transversal | Se abre en T-01 y se actualiza al cierre de T-06 y en T-09 |
| `docs/adr/ADR-NNN-<titulo>.md`: un archivo por decisión con la plantilla del Anexo F, incluidos los supuestos (`alcance`) y lo que no se hace | Transversal | T-09 (se transcriben desde `docs/DECISIONES.md`) |
| `POSTMORTEM.md` | CRED-203 | T-07 |
| `MATRIZ-RIESGOS.md` | CRED-203 | T-07 |
| `COMO-EXTENDER.md` | CRED-203 | T-07 |
| Historia de commits pequeña y legible | Transversal | Todas |
| Evidencia de rendimiento (salida del script Node) | RNF-01 | T-08 |
| Código y pruebas del cliente | CRED-202 | Recortada (ADR-013) |

**Cómo encaja con el kit.** `docs/adr/` es el registro **oficial** que pide el enunciado. `docs/DECISIONES.md` se usa mientras se trabaja: allí se escribe cada ADR en el formato del Anexo F en el momento de decidir. En T-09 cada ADR se copia a su archivo `docs/adr/ADR-NNN-*.md`, con el mismo número, y `DECISIONES.md` queda como índice que apunta a esos archivos. Lo mismo con riesgos: `docs/RIESGOS.md` alimenta `MATRIZ-RIESGOS.md`.

## 7. Ambigüedades y supuestos (cada uno queda en ADR-012, etiqueta `alcance`)
| Id | Ambigüedad | Supuesto | Justificación |
|---|---|---|---|
| S-01 | Dónde viven las pagadoras de la semilla, si "dos entidades" y el Anexo A es configuración | En `application.yml`, bajo `libranza.pagadoras`, junto a los parámetros del Anexo A. Se leen con un puerto de dominio `PagadoraCatalogoPort` | El enunciado limita las entidades a asociado y solicitud; la pagadora es dato de referencia que cambia poco |
| S-02 | `pagadora_id` que no está en el catálogo | 422 `PAGADORA_SIN_CONVENIO` | Sin convenio conocido no se presta. Evita inventar un código nuevo |
| S-03 | "Meses completos a la fecha de la solicitud" | `Period.between(fecha_ingreso, fecha de radicación en Bogotá).toTotalMonths()`. Con `fecha_ingreso` futura, 400 | Concuerda con el escenario: ASO-0001 tiene 30 meses al 2026-12 |
| S-04 | Redondeo | Cálculo en `BigDecimal` (`MathContext.DECIMAL128`). Cada componente (cuota de capital e intereses, cada seguro) se redondea a peso entero con `HALF_UP`. Cuota total y total a pagar son sumas o productos de enteros | Reproduce exactamente el ejemplo (717.042 / 7.000 / 724.042 / 26.065.512) |
| S-05 | Comparar el compromiso con su valor redondeado o con el exacto | Se compara exacto, en enteros: `descuentos + cuota_total > salario × 0,50`. El valor que se muestra va a 4 decimales con `HALF_UP` | El valor redondeado podría dejar pasar un 50,004 %; lo legal es el valor real |
| S-06 | Igualdad con el límite | "> 50 %" y "> 40 %" son estrictos: con 50 % exacto se radica (con advertencia) | Literal del Anexo A |
| S-07 | "Pasado ese plazo" | `VENCIDA` si la fecha actual en Bogotá es posterior a `vence`. El día del vencimiento todavía está `VIGENTE`. El estado se calcula en cada consulta, no se guarda | El incidente de las 10:31 (vencida que seguía `VIGENTE`) muestra el error de congelar el estado |
| S-08 | Significado de `26` y del consecutivo en `SOL-26-NNNNNN` | `26` = año de radicación (2 dígitos, Bogotá). NNNNNN = consecutivo global que no se reinicia por año, con 6 dígitos de relleno (crece a 7 si se pasa) y sigue después de la semilla (3990) | Coincide con la semilla y con el ejemplo; reiniciar por año implica más lógica sin un requisito que la pida |
| S-09 | `ASO-NNNN` con más de 9.999 asociados | Relleno mínimo de 4 dígitos; crece si se pasa. Consecutivo desde 6 | No se rompe el formato de la semilla |
| S-10 | "Si el documento ya existe": qué identifica al asociado y qué se actualiza | Identidad = (`tipo_documento`, `documento`), único. Se actualizan los datos laborales (`pagadora_id`, `fecha_ingreso`, `tipo_contrato`, `salario_neto`, `descuentos_vigentes`) **y el contacto** (`celular`, `correo`). `nombres` no se cambia | El ejemplo del Anexo C usa al ASO-0001 de la semilla (que no tiene celular) y la consulta muestra el celular "XXXXXX2210" que llegó en el POST |
| S-11 | `celular` y `correo` en la semilla | Obligatorios en el POST. En la BD son anulables porque la semilla no los trae; en la consulta salen `null` si no existen | La semilla no los trae |
| S-12 | `GET` con un id mal formado | 404 (no 400) | No se distingue un id inválido de uno ajeno |
| S-13 | `correo` en la consulta | Se devuelve tal cual (el contrato solo enmascara documento y celular) | Literal del contrato. Queda anotado como riesgo de minimización |
| S-14 | Datos del asociado en la consulta | Datos **actuales** del asociado. La oferta (tasa, cuotas, compromiso, vence) es una **foto** guardada al radicar | La oferta entregada no puede cambiar si cambia la configuración o el asociado |
| S-15 | `total_a_pagar` | `cuota_total × plazo_meses` | 724.042 × 36 = 26.065.512, como en el ejemplo |
| S-16 | Emisión del token sin endpoint adicional | Tarea Gradle `generarToken` (herramienta en `src/test`) que firma HS256 con `JWT_SECRET`; expira en 8 h | "endpoints adicionales" y "proveedor de identidad real" están fuera de alcance |
| S-17 | Cuerpo del 400 y del 422 | `ProblemDetail` con `errores: [{campo, motivo}]` (campo con la ruta JSON en snake_case, p. ej. `asociado.salario_neto`) y, en el 422, `codigo` y `detalle` | Contrato del Anexo C sobre RFC 9457 |
| S-18 | Cuerpo del 401 y del 403 | El que da Spring Security por defecto (sin cuerpo, con `WWW-Authenticate`) | El contrato solo fija el código |
| S-19 | Raíz del repositorio | La raíz del kit (`Prueba IAS/`), con el código en `prueba/` | `docs/` ya vive ahí; README y entregables en la raíz |
| S-20 | Valores calculados de las solicitudes de la semilla | Se calculan en la migración con la misma fórmula (`POW`/`ROUND`) a partir del asociado y la tasa del segmento aplicado | La semilla no trae cuotas; la consulta las necesita |

## 8. Fuera de alcance (ADR-013)
- Endpoints adicionales (incluido `POST /auth/login`), más entidades (no hay tablas de pagadora ni de usuario), más de una pantalla, nube, proveedor de identidad real.
- Caché y Redis en el GET (ADR-008). RabbitMQ.
- Implementar el seguro de desempleo (Anexo E): solo se entrega la guía `COMO-EXTENDER.md`.
- Pruebas de integración con MySQL real o de la cadena de seguridad completa (ADR-001, R5). Se compensa con una verificación manual por curl.
- Listados y paginación (no los pide el contrato).
- CRED-202, si no sobra tiempo; entonces queda un ADR que explica qué no se hizo y cómo se haría.

## 9. Mapa de competencias evaluadas
| Competencia | Evidencia |
|---|---|
| Diseño | Hexagonal, dominio rico (`SimuladorLibranza`, `Solicitud`), Strategy de seguros pensada para el Anexo E |
| Pruebas | Unitarias BDD por capa + escenarios Gherkin del enunciado + medición con script Node |
| Seguridad | JWT local, 401/403/404, aislamiento en la consulta, enmascarado, logs sin datos personales |
| Datos | Flyway, foto de la oferta, consecutivos atómicos, `UNIQUE` del documento |
| Rendimiento | Sin caché, PK + agencia, medición a 8 rps |
| Riesgo | POSTMORTEM, MATRIZ-RIESGOS, ADR de lo que no se hace |
| Documentación | README, BITACORA, `docs/adr/`, COMO-EXTENDER |
