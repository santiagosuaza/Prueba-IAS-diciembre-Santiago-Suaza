---
name: probar
description: Lanza el agente tester para escribir y ejecutar las pruebas unitarias (estilo ADR-001 / proyecto 937, con StepVerifier y WebTestClient) de las tareas implementadas y verificar a mano el flujo con curl. Uso /probar [T-01 T-02 ... | todo].
disable-model-invocation: true
argument-hint: [T-xx ... | todo]
---

# /probar

Tareas a probar: $ARGUMENTS

1. **Resuelve qué tareas tocan:**
   - vacío: las tareas marcadas `[x]` en `docs/PLAN.md` que aún no tienen pruebas;
   - `todo`: todas las implementadas;
   - una lista de `T-xx`: esas tareas.
2. **Revisa el entorno.** `pt-mysql` debe estar healthy, porque se necesita para la prueba manual con curl.
3. **Lanza el agente** con la herramienta Agent, `subagent_type: "tester"`, y este prompt:
   > Escribe y ejecuta las pruebas unitarias por capa de las tareas <lista> según tus instrucciones, cumpliendo la sección 10 de `docs/CRITERIOS-REVISION.md` (BDD en español, caso feliz/error/borde, aserciones significativas, sin `@SpringBootTest`, `Mono`/`Flux` verificados con `StepVerifier`, controllers con `WebTestClient.bindToController`). Luego verifica a mano el flujo principal con curl y guarda la evidencia en `docs/EVIDENCIA-PRUEBAS.md`. Reporta cobertura de criterios, salida real de `gradlew test` (desde `prueba/`) y defectos.
4. **Informa a Santiago:**
   - la tabla criterio → prueba → resultado;
   - el resumen real de `gradlew test`;
   - los defectos encontrados.
5. **Si hay defectos en producción:** muéstralos y, sin esperar aprobación, lanza `/desarrollar` con el detalle literal del defecto y luego `/probar` otra vez (máximo 2 vueltas; si persiste, detente y explícalo).
6. **Si todo está en verde:** ejecuta automáticamente `/revisar <tareas>` y, después, el siguiente lote de `/desarrollar`.
