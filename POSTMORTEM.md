# Postmortem: solicitudes visibles entre agencias (1 de diciembre de 2026)

| | |
|---|---|
| **Severidad** | Alta: exposición de datos personales (Ley 1581 de 2012) |
| **Componente causante** | `api-creditos` 3.2.0, bandera `consulta-cache` |
| **Capa** | Aplicación del back-end: caché del caso de uso «consultar solicitud» |
| **Ventana de exposición** | 07:12 a 11:02 (3 h 50 min) |
| **Detección → mitigación** | Primer reporte 09:16 → bandera apagada 11:02 (1 h 46 min) |
| **Formato** | Sin culpables: se analizan el diseño y el proceso, no a las personas |

## 1. Resumen

A las 07:12 se desplegó `api-creditos` 3.2.0 con una caché en memoria para `GET /solicitudes/{id}`. La llave de la caché era **solo el `id`** de la solicitud. Cuando un analista consultaba una solicitud, su respuesta completa (con nombre y datos del asociado) quedaba guardada, y **cualquier otro analista que pidiera el mismo `id` recibía esa respuesta sin pasar por el control de agencia**. El control solo existía en el camino que consulta la base de datos (MISS), no en el camino de la caché (HIT).

Además, la caché no tenía tamaño máximo y guardaba la respuesta 24 h: la memoria de la JVM creció hasta degradar la radicación, y las respuestas guardadas mostraban un estado `VIGENTE` congelado aunque la preaprobación ya hubiera vencido.

## 2. Impacto

| A quién | Qué |
|---|---|
| Asociados | **19 solicitudes** vistas por analistas de otra agencia entre 07:12 y 11:02 (seguridad, 14:00). Sus titulares deben ser notificados según la Ley 1581. |
| Analistas | Al menos tres agencias recibieron datos ajenos (AG-07 a las 09:16, y dos más a las 09:58). Algunos vieron estados equivocados (`VIGENTE` en una solicitud vencida, 10:31). |
| Radicación | El POST pasó de 138 ms a 690 ms de p95 y hubo 4 % de errores 5xx a las 10:50, por presión de memoria. Cerca del pico mensual, eso pone en riesgo la meta de 300 ms. |
| Cooperativa | Obligación legal de notificar, riesgo reputacional y la función de caché apagada antes del cierre de mes. |

## 3. Línea de tiempo y evidencia (hora de Bogotá)

| Hora | Fuente | Hecho | Qué demuestra |
|---|---|---|---|
| 07:10 | Despliegues | `web-radicacion` 5.1.0: colores y formulario | Cambio solo visual (se descarta en §5) |
| **07:12** | Despliegues | `api-creditos` 3.2.0: caché en memoria del GET, **llave = `id`**, **sin tamaño máximo**, **TTL 24 h**, bandera `consulta-cache=on` | Empieza la exposición. La llave no incluye la agencia del que consulta |
| 08:00 | Métricas | GET p95 210 → **34 ms**; heap 48 → 55 % | La caché ya responde; la memoria empieza a crecer |
| 08:05:02–08:05:43 | Log y métricas | Failover de la BD a la réplica; 22 % de 5xx durante 40 s | Incidente aparte y breve (se descarta como causa en §5) |
| 08:09 | DBA (12:30) | La réplica se pone al día | Desde aquí la BD ya no tiene datos atrasados |
| 08:47:31 | Log | `POST … agencia=AG-12 analista=l.rendon doc=1020456789 201 id=SOL-26-003989` | Se radica la solicitud que luego se filtra. **El log trae el documento completo**: hallazgo adicional (§6) |
| 09:13:55 | Log | `GET SOL-26-003989 agencia=AG-12 … 200 cache=MISS t=188ms` | La analista dueña consulta; pasa por la BD y **llena la caché** |
| **09:14:20** | Log | `GET SOL-26-003989 agencia=AG-07 analista=p.vargas 200 cache=HIT t=3ms` | **La prueba de la causa**: una analista de AG-07 recibe la solicitud de AG-12 **desde la caché**, sin consultar la BD ni verificar la agencia |
| 09:16 | Canal | p.vargas reporta que vio una asociada ajena «con nombre y todo» | Primer reporte, 25 s después del HIT |
| 09:30 | Métricas | Heap 81 %, GC p99 410 ms, POST p95 260 ms | La caché sin límite empieza a afectar la radicación |
| 09:41:07 | Log | `GET SOL-26-003921 agencia=AG-07 … 404 cache=MISS t=176ms` | **Contraprueba**: cuando la solicitud no está en caché, el control de agencia funciona y responde 404 |
| 10:02:12 | Log | `GET SOL-26-003921 agencia=AG-21 analista=s.mora 200 cache=MISS` | La dueña la ve por el camino de la BD. Desde ese momento queda en caché, y otra agencia ya la podría recibir |
| 10:31 | Canal | SOL-26-003904 «venció ayer a medianoche y sigue saliendo VIGENTE» | La respuesta guardada congela el estado hasta 24 h |
| 10:50 | Métricas | Heap 93 %, GC p99 1.900 ms, POST p95 690 ms, 5xx 4 % | Memoria agotada por la caché sin límite |
| 10:52 | Canal | SRE propone subir a 8 instancias | Hipótesis descartada (§5) |
| **11:02** | Canal | Se apaga `consulta-cache` en caliente, sin desplegar | Mitigación |
| 11:03 | Canal (11:10) | No hay reportes nuevos de solicitudes ajenas | **La fuga se detiene en cuanto se apaga la caché** |
| 11:15 | Métricas | GET 205 ms, POST 150 ms, heap 52 %, GC 35 ms | Todo vuelve a la línea base de las 07:00 |
| 11:25 | Canal | Rollback de `web-radicacion` a 5.0.4: «sin cambios en métricas» | Confirma que el front no tenía relación |
| 14:00 | Seguridad | 19 solicitudes expuestas entre 07:12 y 11:02 | Alcance confirmado |
| 15:40 | Producto | Pide la caché de vuelta antes del cierre de mes | Ver §7 |

## 4. Causa raíz y capa

**Capa: aplicación del back-end** (`api-creditos`, caso de uso de consulta). No es la base de datos, ni el front, ni la infraestructura.

**Causa raíz:** la caché se puso **delante** de la autorización por agencia y con una llave que **no incluía la agencia** del que consulta. El flujo quedó así:

```text
GET /solicitudes/{id}
  ├─ ¿id en caché? ── sí ──► devuelve la respuesta guardada   ← sin verificar agencia (HIT)
  └─ no ──► consulta BD con id + agencia ──► 404 o 200, y guarda en caché por id (MISS)
```

La regla «una solicitud de otra agencia, para él, no existe» se cumplía en un solo camino. El primer analista que pedía un `id` decidía qué recibían todos los demás durante 24 h.

**Causas que contribuyeron:**
1. **Se guardaba la respuesta completa**, con datos personales, y no solo lo necesario.
2. **Sin tamaño máximo ni métrica de la caché**: el heap creció de 48 % a 93 % y degradó un endpoint que no la usaba (el POST).
3. **Se guardaba el estado ya calculado** (`VIGENTE`/`VENCIDA`), que depende de la fecha de lectura, por 24 h.
4. **Ninguna prueba automática de acceso cruzado** entre agencias, y en particular ninguna con la caché encendida.
5. **El cambio se evaluó solo por rendimiento** («baja el p95 de 210 a 35 ms»), sin revisión de seguridad aunque tocaba datos personales.
6. **El log de la radicación escribe el documento completo** (08:47:31).

## 5. Hipótesis descartadas

| Hipótesis | Quién y cuándo | Por qué se descarta |
|---|---|---|
| **El front nuevo** (`web-radicacion` 5.1.0) | soporte-n1, 09:58 | Los reportes cesan a las **11:03**, justo al apagar la bandera del API (11:02), y **antes** del rollback del front (11:25), que no cambió nada. El log de 09:14:20 muestra que fue el **API** el que respondió 200 desde su caché. El front solo pinta lo que recibe. |
| **La réplica atrasada tras el failover** | dba-turno, 10:20 | El failover explica el 22 % de 5xx durante 40 s a las 08:05. Pero la réplica se puso al día a las **08:09**, y la fuga siguió hasta las 11:02. Una réplica atrasada da datos **viejos de la misma consulta**, no datos de **otra agencia**. Tampoco explica el `VIGENTE` congelado: eso sale de la caché de 24 h. |
| **Falta de capacidad: subir a 8 instancias** | sre-turno, 10:52 | La lentitud del POST viene de la presión de memoria (GC p99 de 1.900 ms). Con 8 instancias habría 8 cachés sin límite: más memoria total, el mismo crecimiento por instancia y **la misma fuga**. Lo prueba que a las 11:15, con 4 instancias y la caché apagada, el POST volvió a 150 ms. |

## 6. Acciones para que no se repita

| # | Acción | Tipo | Responsable (rol) | Cómo se ve en este corte |
|---|---|---|---|---|
| 1 | La agencia del token va **dentro de la consulta** (`WHERE id = ? AND agencia = ?`) y el dominio la verifica otra vez. Un id ajeno, inexistente o mal formado responde el mismo 404. | Corrige | Desarrollador | `SolicitudR2dbcRepository.findByIdAndAgencia`, `Solicitud.esVisiblePara`, ADR de aislamiento |
| 2 | Prueba automática de acceso cruzado: AG-07 pide una solicitud de AG-12 → 404. Es compuerta del pipeline. | Previene | Desarrollador / líder técnico | Prueba del escenario Gherkin 4 |
| 3 | Si hay caché: llave `(agencia, id)` o caché **detrás** de la autorización, tamaño máximo, TTL corto, métricas de tamaño y aciertos. | Previene | Desarrollador | Ver §7; este corte no usa caché (ADR-008) |
| 4 | El estado `VIGENTE`/`VENCIDA` se calcula **al leer**, con el reloj de Bogotá; nunca se guarda. | Corrige | Desarrollador | `Solicitud.estadoAl(fecha)` |
| 5 | Ningún dato personal en logs: ni documento, ni celular, ni nombre. | Corrige | Desarrollador / oficial de datos | `GlobalExceptionHandler` registra solo campo o código |
| 6 | Revisión de seguridad obligatoria para todo cambio que toque datos personales, aunque venga detrás de una bandera. | Proceso | Líder técnico / seguridad | Checklist del PR |
| 7 | Alertas: heap > 80 %, GC p99 > 200 ms, y respuestas 200 de un id para más de una agencia. | Detecta | SRE | Pendiente fuera de este corte |
| 8 | Notificar a los titulares de las 19 solicitudes según la Ley 1581. | Repara | Oficial de protección de datos | Fuera del código |

## 7. Cómo cumplir la petición de las 15:40 sin reabrir la fuga

La petición es razonable: la meta del GET es p95 < 150 ms y a las 07:00 estaba en 210 ms. La ruta propuesta tiene tres pasos, en este orden:

1. **Medir antes de cachear.** En este corte el GET es una lectura por clave primaria **más agencia** y una lectura del asociado por clave primaria, sin nada bloqueante (WebFlux con R2DBC). Debería cumplir los 150 ms **sin caché**. Se verifica con la misma herramienta de carga que mide el POST (`carga/radicar-8rps.mjs` en modo GET). Si cumple, no se agrega caché: es la opción más segura.
2. **Si aun así hace falta, una caché segura por diseño:**
   - **Detrás de la autorización**, o con llave **`(agencia, id)`**: un HIT solo puede devolver algo que esa agencia ya podía ver.
   - **Sin datos personales**: se guarda solo la foto financiera de la oferta (inmutable una vez radicada). El asociado se sigue leyendo por PK, o se enmascara antes de guardar.
   - **No se guarda el estado**: `VIGENTE`/`VENCIDA` se calcula al leer.
   - **Tamaño máximo** (por ejemplo, el volumen de un día: 2.600 solicitudes), **TTL corto** y métricas de tamaño, aciertos y desalojos. La solicitud no cambia después de radicada, así que no hace falta invalidar.
   - Con varias instancias, una caché compartida (por ejemplo Redis) con las mismas reglas, para no multiplicar la memoria.
3. **Encenderla con compuertas:**
   - La prueba automática de acceso cruzado **con la caché encendida** (AG-12 consulta, luego AG-07 pide el mismo id → **404**) pasa en el pipeline antes de desplegar.
   - Revisión de seguridad aprobada.
   - Bandera encendida primero en una agencia piloto, con la alerta de «un id respondido a dos agencias» activa y el apagado en caliente probado.
   - Se amplía a todas las agencias solo después de un día sin alertas, antes del cierre de mes.
