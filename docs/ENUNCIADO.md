| | |
|---|---|
| **De** | Líder técnico, Crédito Digital — Cooperativa Trébol Andino |
| **Para** | Candidato(a) a Desarrollador(a) de Software |
| **Asunto** | Ejercicio técnico DD-FS-20261211-libz · Radicación de crédito de libranza |
| **Duración** | 120 minutos de reloj, contados desde que abres este archivo |

---

> **TL;DR** — Vas a construir el servicio (y, si te alcanza, la pantalla) que calcula y radica un crédito de libranza, a escribir el postmortem de un incidente de fuga de información entre agencias y a dejar listo cómo extender el producto. Tres tickets, un registro de decisiones en formato ADR y una bitácora con tres horas. Lo que no alcances, lo explicas.

---

## ☑ Lo que debe existir en tu repositorio al final

- [ ] `README.md` — instalar, ejecutar y **probar con un solo comando**.
- [ ] `BITACORA.md` — tres horas: inicio, cierre de CRED-201 y fin. Lo que faltó y cómo lo harías.
- [ ] `docs/adr/` — **un archivo por decisión** (`ADR-001-<titulo>.md`, `ADR-002-…`), con la plantilla del Anexo F.
- [ ] `POSTMORTEM.md` — ticket CRED-203.
- [ ] `MATRIZ-RIESGOS.md` — ticket CRED-203.
- [ ] `COMO-EXTENDER.md` — ticket CRED-203.
- [ ] Historia de commits pequeña y legible (se revisa).

---

## Reglas de juego

| Regla | Detalle |
|---|---|
| Orden de prioridad | CRED-201 → CRED-203 → CRED-202. Si debes recortar, recorta desde el final. |
| Tiempo sugerido | CRED-201: 35 min · CRED-202: 25 min · CRED-203: 20 min · ADR y bitácora: 15 min · holgura: 25 min |
| Dudas | No se responden preguntas. Decide, registra el supuesto en un ADR y continúa. |
| Tecnología | Libre: lenguaje, framework, base de datos (local o embebida) y framework de interfaz. |
| Fuera de alcance | Más de una pantalla, endpoints o entidades adicionales, despliegue en la nube, proveedor de identidad real, diseño visual de alta fidelidad. |
| IA | Permitida. En la sustentación (30 min, sin IA) recorrerás tu código de memoria, defenderás cada ADR y harás un cambio en vivo. Lo que no puedas explicar no cuenta. |
| Qué se valora | La solución adecuada al contexto (seguridad, rendimiento, mantenibilidad), no solo que funcione. |

---

## El negocio en cinco párrafos

**Trébol Andino** es una cooperativa de ahorro y crédito con 54 agencias. Su producto estrella es el **crédito de libranza**: el asociado autoriza a la empresa donde trabaja (la *pagadora*) a descontar la cuota directamente de su nómina. Solo se presta a asociados cuya pagadora tiene convenio vigente con la cooperativa.

Unos **310 analistas** radican cerca de **2.600 solicitudes al día**. El pico ocurre los primeros cinco días hábiles de cada mes, entre las 8 y las 10 de la mañana, cuando llegan las nóminas: hasta **8 radicaciones por segundo** en todo el país.

El analista atiende al asociado en la agencia, en un computador que **comparten varios analistas por turnos**; nadie cierra el navegador entre una atención y otra. Cada analista pertenece a una sola agencia y **solo puede ver las solicitudes de su agencia**: una solicitud de otra agencia, para él, **no existe**.

La cuota de una libranza no puede comprometer más de la mitad del salario del asociado. Por eso, antes de radicar, el sistema calcula la cuota y la compara con lo que el asociado ya tiene descontado de nómina.

El 1 de diciembre de 2026 un analista de una agencia vio la solicitud de un asociado de otra agencia. La cooperativa apagó la función nueva que lo causó y ahora quiere el corte reconstruido, con el postmortem y la ruta para encenderla de nuevo sin repetir el error.

---

## Ticket CRED-201 · Servicio de radicación (API + persistencia)

**Como** analista de agencia **quiero** radicar una solicitud de libranza y consultarla después **para** entregar al asociado su cuota y la vigencia de la preaprobación.

Implementa los dos endpoints del **Anexo C** sobre **dos entidades: asociado y solicitud**. Usa el Anexo B como semilla y el Anexo A como configuración (no como tablas).

### Reglas del producto

1. La cuota de capital e intereses es **fija** (sistema francés) con la tasa mensual vencida del segmento de riesgo de la pagadora:

   `cuota = monto × i × (1 + i)^n ÷ ((1 + i)^n − 1)`

2. Si el asociado lleva **menos de 12 meses completos** en la pagadora a la fecha de la solicitud, se usa la tasa del **segmento siguiente** (A → B, B → C). Un segmento C que deba subir **no se financia**.
3. El **seguro de vida deudor** es obligatorio: tasa mensual sobre el monto aprobado, sumado a la cuota.
4. **Cuota total mensual** = capital e intereses + seguros. Todo en pesos enteros.
5. **Compromiso** = (descuentos vigentes + cuota total) ÷ salario neto. Por encima del límite legal no se radica; por encima del umbral de alerta se radica con advertencia.
6. La preaprobación **vence 10 días calendario** después de radicada. La consulta la muestra como `VENCIDA` pasado ese plazo.
7. Un analista que consulta una solicitud de **otra agencia recibe 404**.
8. Si el documento del asociado ya existe, se actualizan sus datos laborales con los enviados.

### Criterios de aceptación

```gherkin
Escenario: Radicación dentro de la capacidad
  Dado el asociado del ejemplo del Anexo C, con 30 meses en la pagadora PAG-02 (segmento B)
  Cuando el analista radica 20.000.000 a 36 meses
  Entonces recibe 201 con cuota_total 724.042 y sin advertencias

Escenario: Antigüedad menor a 12 meses
  Dado un asociado con 8 meses en una pagadora de segmento A
  Cuando radica cualquier monto
  Entonces la tasa aplicada es la del segmento B

Escenario: Compromiso por encima del límite
  Dado un asociado cuyo compromiso con la nueva cuota supera el 50 %
  Cuando radica
  Entonces recibe 422 con codigo CAPACIDAD_INSUFICIENTE y no se guarda nada

Escenario: Solicitud de otra agencia
  Dado una solicitud radicada en la agencia AG-12
  Cuando un analista de AG-07 la consulta
  Entonces recibe 404, igual que si el id no existiera
```

**Entregables:** código del servidor, pruebas del servidor, `README.md`.

---

## Ticket CRED-202 · Pantalla «Radicar libranza»

**Como** analista **quiero** diligenciar la solicitud en una sola pantalla **para** ver la cuota y radicarla sin errores.

- Formulario con los datos del asociado, los laborales y la solicitud (monto y plazo). Resultado con: tasa aplicada, cuota de capital e intereses, seguros, cuota total, compromiso, advertencias y vencimiento.
- Los analistas copian los montos del desprendible de nómina **tal como vienen**: `$ 4.200.000` o `4.200.000`.
- El plazo se elige entre 12 y 72 meses **también con teclado**.
- Las validaciones del formulario son las mismas del servidor; un error del servidor aparece **junto al campo** que lo causó.
- Botón **«Nueva atención»**: deja la pantalla sin rastro del asociado anterior. Lo mismo tras **5 minutos sin actividad**.
- El resultado muestra documento y celular **enmascarados**.
- Accesibilidad **WCAG 2.2 AA**.

**Entregables:** código del cliente, pruebas del cliente.

---

## Ticket CRED-203 · Postmortem, riesgos y extensión

Con lo ocurrido el 1 de diciembre (**Anexo D**):

- **`POSTMORTEM.md`** — Qué pasó, para quién y cuánto duró; **causa raíz y capa**; evidencia citada **por hora** del registro; hipótesis que descartaste y por qué; acciones para que no se repita; y **cómo cumplir la petición de las 15:40** sin reabrir la fuga.
- **`MATRIZ-RIESGOS.md`** — Riesgos técnicos de **tu** corte, en una matriz probabilidad × impacto, cada uno con su mitigación y su responsable (rol).
- **`COMO-EXTENDER.md`** — Instrucciones para que un desarrollador junior agregue, sin ayuda, el **seguro de desempleo opcional** del **Anexo E**.

---

## Requisitos no funcionales

| Atributo | Meta |
|---|---|
| Radicación (`POST /solicitudes`) | p95 < 300 ms sostenido a 8 solicitudes/s |
| Consulta (`GET /solicitudes/{id}`) | p95 < 150 ms |
| Pantalla | LCP < 2,5 s en equipo de agencia; Chrome y Edge |
| Accesibilidad | WCAG 2.2 AA; todo el formulario operable con teclado |
| Datos personales | Ni en el equipo compartido al terminar la atención, ni en logs ni en cachés |
| Aislamiento | Cada analista ve solo las solicitudes de su agencia |
| Identidad | Token firmado emitido localmente con analista, agencia y rol `ANALISTA` |

**Verificación mínima:** pruebas automatizadas con un solo comando, **una medición de rendimiento** del endpoint más exigido y **una revisión automática de accesibilidad**. En un ADR indica qué probaste, qué no y por qué.

---

## Cómo sabemos que terminaste

| Ticket | Terminado cuando… |
|---|---|
| CRED-201 | Los endpoints cumplen las reglas y los criterios de aceptación, y las pruebas pasan con un comando. |
| CRED-202 | La pantalla funciona contra tu API, valida igual que el servidor y sus pruebas pasan. |
| CRED-203 | El postmortem ubica la causa en la capa correcta con evidencia, y la guía permite extender sin ayuda. |
| ADR y bitácora | Cada decisión tiene alternativas y la bitácora tiene las tres horas. |

---

# Anexos

## Anexo A · Parámetros del producto (configuración)

```yaml
libranza:
  monto:        { minimo: 1000000, maximo: 80000000 }      # COP
  plazo_meses:  { minimo: 12, maximo: 72 }
  tasa_mensual_vencida_por_segmento:                        # sobre saldo
    A: 0.0110      # 1,10 % MV
    B: 0.0145      # 1,45 % MV
    C: 0.0185      # 1,85 % MV
  antiguedad_minima_meses: 12          # por debajo, se usa el segmento siguiente
  seguro_vida_deudor_por_mil_mensual: 0.35    # sobre el monto
  compromiso:
    limite_legal: 0.50                 # > 50 %  → 422 CAPACIDAD_INSUFICIENTE
    umbral_alerta: 0.40                # > 40 %  → advertencia COMPROMISO_ALTO
  vigencia_preaprobacion_dias: 10
  zona_horaria: America/Bogota
```

## Anexo B · Semilla

```json
{
  "pagadoras": [
    { "id": "PAG-01", "nombre": "Hospital San Telmo",            "segmento": "A", "convenio_vigente": true  },
    { "id": "PAG-02", "nombre": "Distribuidora Ríos del Valle",  "segmento": "B", "convenio_vigente": true  },
    { "id": "PAG-03", "nombre": "Confecciones Tamarindo",        "segmento": "C", "convenio_vigente": true  },
    { "id": "PAG-04", "nombre": "Alcaldía de Villa Serena",      "segmento": "A", "convenio_vigente": true  },
    { "id": "PAG-05", "nombre": "Transportes La Garza",          "segmento": "B", "convenio_vigente": false }
  ],
  "asociados": [
    { "id": "ASO-0001", "tipo_documento": "CC", "documento": "1020456789", "nombres": "Natalia Ospina Cárdenas",
      "pagadora_id": "PAG-02", "fecha_ingreso": "2024-06-01", "tipo_contrato": "INDEFINIDO",
      "salario_neto": 4200000, "descuentos_vigentes": 950000 },
    { "id": "ASO-0002", "tipo_documento": "CC", "documento": "43871220", "nombres": "Ruth Elena Montoya",
      "pagadora_id": "PAG-01", "fecha_ingreso": "2026-03-15", "tipo_contrato": "INDEFINIDO",
      "salario_neto": 3100000, "descuentos_vigentes": 0 },
    { "id": "ASO-0003", "tipo_documento": "CE", "documento": "998812", "nombres": "Iván Dario Pérez Lugo",
      "pagadora_id": "PAG-03", "fecha_ingreso": "2021-08-02", "tipo_contrato": "INDEFINIDO",
      "salario_neto": 5600000, "descuentos_vigentes": 2300000 },
    { "id": "ASO-0004", "tipo_documento": "CC", "documento": "71338904", "nombres": "Hernán Castaño Ruiz",
      "pagadora_id": "PAG-04", "fecha_ingreso": "2019-02-01", "tipo_contrato": "FIJO",
      "salario_neto": 2650000, "descuentos_vigentes": 400000 },
    { "id": "ASO-0005", "tipo_documento": "PA", "documento": "AQ552190", "nombres": "Daniela Suárez Peña",
      "pagadora_id": "PAG-03", "fecha_ingreso": "2026-09-01", "tipo_contrato": "FIJO",
      "salario_neto": 2900000, "descuentos_vigentes": 150000 }
  ],
  "solicitudes": [
    { "id": "SOL-26-003987", "asociado_id": "ASO-0004", "agencia": "AG-03", "analista": "m.quintero",
      "monto": 8000000,  "plazo_meses": 12, "segmento_aplicado": "A", "radicada": "2026-11-20T09:05:00-05:00" },
    { "id": "SOL-26-003988", "asociado_id": "ASO-0002", "agencia": "AG-07", "analista": "p.vargas",
      "monto": 12000000, "plazo_meses": 24, "segmento_aplicado": "B", "radicada": "2026-12-01T08:21:00-05:00" },
    { "id": "SOL-26-003989", "asociado_id": "ASO-0001", "agencia": "AG-12", "analista": "l.rendon",
      "monto": 20000000, "plazo_meses": 36, "segmento_aplicado": "B", "radicada": "2026-12-01T08:47:00-05:00" }
  ]
}
```

## Anexo C · Contrato

```yaml
# Autenticación: Bearer firmado localmente. Claims: sub (analista), agencia, rol = ANALISTA.

POST /solicitudes:            # rol ANALISTA
  request:
    asociado:
      tipo_documento: CC            # CC | CE | PA
      documento: "1020456789"
      nombres: Natalia Ospina Cárdenas
      celular: "3157782210"
      correo: natalia.ospina@correo.co
      pagadora_id: PAG-02
      fecha_ingreso: 2024-06-01
      tipo_contrato: INDEFINIDO     # INDEFINIDO | FIJO
      salario_neto: 4200000
      descuentos_vigentes: 950000
    monto: 20000000
    plazo_meses: 36
  responses:
    201:
      id: SOL-26-004512
      asociado_id: ASO-0001
      segmento_aplicado: B
      tasa_mensual: 0.0145
      cuota_capital_interes: 717042
      seguros: { VIDA_DEUDOR: 7000 }
      cuota_total: 724042
      total_a_pagar: 26065512
      compromiso: 0.3986
      advertencias: []              # COMPROMISO_ALTO
      vence: 2026-12-21
    400: datos inválidos, con lista de { campo, motivo }
    401: sin token o token inválido
    403: rol distinto de ANALISTA
    422: { codigo, detalle }        # CAPACIDAD_INSUFICIENTE | SEGMENTO_NO_FINANCIABLE | PAGADORA_SIN_CONVENIO

GET /solicitudes/{id}:        # rol ANALISTA
  responses:
    200: solicitud completa con asociado; documento "XXXXXX6789" y celular "XXXXXX2210";
         estado VIGENTE | VENCIDA
    404: no existe o es de otra agencia
```

## Anexo D · Lo que pasó el 1 de diciembre de 2026

**Despliegues del día**

| Hora | Componente | Versión | Nota del cambio |
|---|---|---|---|
| 07:10 | web-radicacion | 5.1.0 | Nueva paleta de colores y reorganización del formulario |
| 07:12 | api-creditos | 3.2.0 | «Caché en memoria para el GET de solicitudes; baja el p95 de 210 a 35 ms». Bandera `consulta-cache=on`. Llave de caché: `id` de la solicitud. Sin tamaño máximo. TTL 24 h |

**Métricas (api-creditos, 4 instancias)**

| Hora | GET p95 | POST p95 | Heap JVM | Pausas GC p99 | Errores 5xx |
|---|---|---|---|---|---|
| 07:00 | 210 ms | 140 ms | 48 % | 30 ms | 0 % |
| 08:00 | 34 ms | 138 ms | 55 % | 32 ms | 0 % |
| 08:05 | — | — | — | — | 22 % durante 40 s |
| 09:30 | 36 ms | 260 ms | 81 % | 410 ms | 0,3 % |
| 10:50 | 41 ms | 690 ms | 93 % | 1.900 ms | 4 % |
| 11:15 | 205 ms | 150 ms | 52 % | 35 ms | 0 % |

**Extracto de logs de api-creditos**

```text
2026-12-01T08:05:02 WARN  db failover primary→replica iniciado
2026-12-01T08:05:43 INFO  db failover completado; pool reconectado
2026-12-01T08:47:31 INFO  POST /solicitudes agencia=AG-12 analista=l.rendon doc=1020456789 201 id=SOL-26-003989
2026-12-01T09:13:55 INFO  GET /solicitudes/SOL-26-003989 agencia=AG-12 analista=l.rendon 200 cache=MISS t=188ms
2026-12-01T09:14:20 INFO  GET /solicitudes/SOL-26-003989 agencia=AG-07 analista=p.vargas 200 cache=HIT t=3ms
2026-12-01T09:41:07 INFO  GET /solicitudes/SOL-26-003921 agencia=AG-07 analista=p.vargas 404 cache=MISS t=176ms
2026-12-01T10:02:12 INFO  GET /solicitudes/SOL-26-003921 agencia=AG-21 analista=s.mora 200 cache=MISS t=181ms
```

**Canal #incidentes-credito (extracto)**

> **09:16 · p.vargas (AG-07):** me abrió la solicitud de una asociada que no es de mi agencia, puse mal un número y me salió con nombre y todo 😳
> **09:58 · soporte-n1:** dos agencias más reportan lo mismo. ¿Será el front nuevo? Cambió todo el formulario hoy.
> **10:20 · dba-turno:** el failover de las 8:05 dejó la réplica de lectura atrasada; puede que estén leyendo datos viejos.
> **10:31 · s.mora (AG-21):** la solicitud SOL-26-003904 venció ayer a medianoche y me sigue saliendo VIGENTE.
> **10:52 · sre-turno:** el POST está lento y el heap va en 93 %. Propongo subir a 8 instancias.
> **11:02 · lider-tecnico:** apagamos `consulta-cache` en caliente, sin desplegar.
> **11:10 · soporte-n1:** desde las 11:03 no hay reportes nuevos de solicitudes ajenas.
> **11:25 · lider-tecnico:** igual hacemos rollback de web-radicacion a 5.0.4 por si acaso. Sin cambios en métricas.
> **12:30 · dba-turno:** confirmo: la réplica se puso al día a las 08:09.
> **14:00 · seguridad:** 19 solicitudes vistas por analistas de otra agencia entre 07:12 y 11:02. Se notificará según la Ley 1581.
> **15:40 · gerente-producto:** necesitamos la caché de vuelta antes del cierre de mes. Sin ella el GET incumple los 150 ms acordados.

## Anexo E · Extensión: seguro de desempleo opcional

- El asociado puede **elegir** el seguro de desempleo al radicar.
- Tasa: **1,20 por mil mensual** sobre el monto.
- Solo para asociados con contrato **INDEFINIDO**; con contrato FIJO se rechaza.
- Se suma a la cuota total y, por lo tanto, **cuenta para el compromiso**.

## Anexo F · Plantilla de ADR (un archivo por decisión en `docs/adr/`)

```markdown
# ADR-NNN: <decisión en una frase>

Estado: aceptada | reemplazada por ADR-MMM
Fecha y hora: <AAAA-MM-DD HH:MM>
Etiquetas: stack · arquitectura · datos · seguridad · rendimiento · pruebas · operación · alcance

## Problema
<Qué fuerza a decidir. Cita el ticket, la regla o el anexo.>

## Opciones
| Opción | A favor | En contra |
|---|---|---|
| 1. … | … | … |
| 2. … | … | … |

## Decisión
<La opción elegida y el argumento que la define en este contexto.>

## Qué acepto a cambio
<Deuda, riesgo o costo que asumo.>

## Evidencia
<Archivo, prueba, commit o medición donde se ve.>
```

Incluye ADR también para **supuestos** (etiqueta `alcance`) y para **lo que decidiste no hacer**.

## Anexo G · Glosario

- **Libranza:** crédito cuya cuota se descuenta de la nómina del asociado por autorización suya a la pagadora.
- **Pagadora:** empresa empleadora con convenio de descuento con la cooperativa.
- **Segmento de riesgo:** calificación de la pagadora (A, B, C) que define la tasa.
- **Tasa mensual vencida (MV):** interés que se liquida al final de cada mes sobre el saldo.
- **Sistema francés:** amortización con cuota fija de capital e intereses.
- **Compromiso:** proporción del salario neto que ya está comprometida en descuentos, incluida la nueva cuota.
- **Preaprobación:** oferta de crédito con vigencia limitada que el analista entrega al asociado.
- **Asociado:** persona afiliada a la cooperativa. Su identificación, contacto y salario son datos personales (Ley 1581 de 2012).
