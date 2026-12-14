---
name: revisar
description: Lanza el agente revisor para verificar el código y las pruebas contra los criterios obligatorios de docs/CRITERIOS-REVISION.md y generar docs/REVISION.md. Uso /revisar [T-xx ... | todo].
disable-model-invocation: true
argument-hint: [T-xx ... | todo]
---

# /revisar

Alcance: $ARGUMENTS (vacío = lo implementado desde la última revisión; `todo` = proyecto completo, obligatorio antes de entregar).

1. **Verifica que haya algo que revisar:** debe existir código en `prueba/src/main/java`. Si no hay, indícalo y detente.
2. **Lanza el agente** con la herramienta Agent, `subagent_type: "revisor"`, y este prompt:
   > Revisa <alcance> contra `docs/CRITERIOS-REVISION.md` según tus instrucciones. Ejecuta las verificaciones automáticas, `gradlew build` (desde `prueba/`) y la revisión de `build.gradle`, y escribe `docs/REVISION.md`.
3. **Presenta a Santiago:**
   - el veredicto;
   - la tabla por sección;
   - los hallazgos **Bloqueantes** y **Mayores**, con archivo y línea.
4. **Si hay hallazgos Bloqueantes o Mayores,** corrígelos sin esperar aprobación:
   - los de código, con `/desarrollar` y el detalle literal del hallazgo;
   - los de pruebas, con `/probar`.

   Después, `/revisar` otra vez (máximo 2 vueltas). Los Menores se corrigen si son baratos; si no, se aceptan por escrito en `docs/REVISION.md`.
5. **Si el veredicto es ✅,** sigue automáticamente con la siguiente tarea o, si ya no quedan, con la documentación (`documentacion-entrega`) y `docs/CHECKLIST-ENTREGA.md`.
