---
name: preparar-sustentacion
description: Usar después de entregar el reto para preparar la sustentación de 30 minutos. Genera guion, preguntas probables del evaluador por competencia y respuestas basadas en el código real entregado.
---

# Preparar la sustentación (30 min)

Se evalúa: claridad en cada decisión y su porqué, y dominio completo del contexto de negocio.

## Pasos
1. Leer `docs/ANALISIS.md`, `docs/DECISIONES.md`, `docs/RIESGOS.md`, README y el código entregado (no inventar nada que no esté en el código).
2. Generar `docs/SUSTENTACION.md` con:
   - **Guion de 10 min**: negocio (2) → arquitectura y modelo (3) → demo del flujo principal (3) → pruebas, seguridad y riesgos (2).
   - **Mapa de decisiones**: cada decisión con “por qué” en una frase y la alternativa descartada.
   - **Preguntas probables** (mínimo 3 por competencia) con respuesta corta basada en el código:
     1. Diseño (18 %): ¿por qué esta arquitectura? ¿qué principio SOLID aplicaste y dónde? ¿complejidad de X? ¿cómo escalaría?
     2. Diagnóstico (18 %): ¿qué problema tuviste y cómo encontraste la causa?
     3. Pruebas (15 %): ¿qué no está probado y por qué? ¿cómo pruebas la concurrencia?
     4. Mantenibilidad (10 %): ¿cómo agrego una nueva regla/variante sin tocar lo existente?
     5. Seguridad (10 %): ¿qué vulnerabilidades consideraste? ¿qué pasa si envío datos maliciosos?
     6. Integración y datos (8 %): ¿por qué esos índices? ¿qué pasa si dos usuarios hacen X al tiempo? ¿por qué ese aislamiento/bloqueo?
     7. Cambios y documentación (8 %): ¿cómo otro dev ejecuta y evoluciona esto?
     8. Riesgo técnico (7 %): ¿cuál es el mayor riesgo de tu solución en producción?
     9. Coordinación (6 %): ¿cómo dividirías esto en tareas para un equipo? ¿qué le enseñarías a un junior de este código?
   - **Qué haría con más tiempo** (priorizado) y **errores/limitaciones conocidas** dichos con honestidad.
   - **Uso de la IA**: qué se delegó a la IA, cómo se verificó lo que generó y qué se corrigió. Hay que poder explicar cada línea.
3. Hacer un simulacro: pedir a Claude que actúe como evaluador y haga preguntas de una en una, repreguntando cuando la respuesta sea vaga.
