---
name: desarrollar
description: Lanza el agente desarrollador para implementar tareas de docs/PLAN.md. Uso /desarrollar [T-01 T-02 ... | siguiente | todo]. Sin argumento implementa la siguiente tarea pendiente.
disable-model-invocation: true
argument-hint: [T-xx ... | siguiente | todo]
---

# /desarrollar

Tareas pedidas: $ARGUMENTS

1. **Verifica que haya plan.** Debe existir `docs/PLAN.md` confirmado. Si no existe, indica que primero se ejecuta `/planificar` y detente.
2. **Resuelve qué tareas tocan:**
   - vacío o `siguiente`: la primera tarea `T-xx` no marcada como hecha en `docs/PLAN.md`;
   - `todo`: todas las pendientes en orden, por lotes de 2 o 3 tareas por llamada al agente, para poder reportar avance;
   - una lista de `T-xx`: esas tareas.
3. **Revisa el entorno.** `docker ps` debe mostrar `pt-mysql` healthy (Docker Desktop abierto). Si no, ejecuta `docker compose up -d` (sin el perfil `mq`).
4. **Lanza el agente** con la herramienta Agent, `subagent_type: "desarrollador"`, y este prompt:
   > Implementa las tareas <lista> de `docs/PLAN.md` según tus instrucciones, cumpliendo `docs/CRITERIOS-REVISION.md`. Reporta archivos por capa, evidencia de compilación y curl, resultado de la autorrevisión, desviaciones y criterios para el tester.
   Si se invoca para corregir hallazgos de `docs/REVISION.md` o defectos del tester, inclúyelos literalmente en el prompt.
5. **Marca el avance.** Cuando el agente termine, marca en `docs/PLAN.md` las tareas completadas (`[x] T-xx`).
6. **Informa a Santiago:**
   - qué quedó hecho y con qué evidencia real;
   - desviaciones del plan;
   - tiempo consumido frente al estimado.
7. **Sigue automáticamente**, sin esperar aprobación: ejecuta `/probar <tareas>` para esas tareas y, si quedan pendientes, continúa con el siguiente lote. Detente solo si falta algo que solo Santiago puede hacer.
8. **Commits:** pide a los agentes `git add` con rutas explícitas (nunca `git add -A` ni `.`): con agentes en paralelo, un commit puede arrastrar archivos ajenos o chocar con `index.lock`.
