---
name: planificar
description: Lanza el agente planificador sobre el enunciado del reto para generar docs/ANALISIS.md y docs/PLAN.md. Uso /planificar <ruta del enunciado o texto pegado>.
disable-model-invocation: true
argument-hint: <ruta-del-enunciado | texto del enunciado>
---

# /planificar

Entrada: $ARGUMENTS

1. **Ubica el enunciado.**
   - Si la entrada es una ruta, verifica que el archivo existe. Si es PDF, DOCX u otro formato, extrae el texto y guárdalo en `docs/ENUNCIADO.md`, sin resumirlo.
   - Si la entrada es texto pegado, guárdalo literal en `docs/ENUNCIADO.md`.
   - Si no hay entrada, busca `docs/ENUNCIADO.md`. Si tampoco existe, pide el enunciado y detente.
2. **Prepara el equipo si hace falta.** Si el enunciado pide preparación previa (scripts o datos), avisa a Santiago antes de seguir, porque cuenta dentro de las 2 h 15 min.
3. **Lanza el agente** con la herramienta Agent, `subagent_type: "planificador"`, y este prompt:
   > Analiza el enunciado en `docs/ENUNCIADO.md` y genera `docs/ANALISIS.md` y `docs/PLAN.md` según tus instrucciones. Hora de inicio del reto: <hora si Santiago la indicó>; ajusta el presupuesto de tiempo a lo que resta.
4. **Presenta el resultado a Santiago:**
   - resumen;
   - lista de tareas `T-xx` con tiempos;
   - supuestos;
   - **preguntas abiertas**, usando AskUserQuestion si hay decisiones que son suyas.
5. **Ajusta y espera.** Aplica sus respuestas en `docs/ANALISIS.md`, `docs/PLAN.md` y `docs/DECISIONES.md`. **No pases a desarrollo** hasta que Santiago confirme el plan. Después, sugiere `/desarrollar`.
