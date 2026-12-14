# Checklist de entrega

## Cumplimiento del enunciado
- [ ] Cada RF/RN de `docs/ANALISIS.md` está implementado o explícitamente marcado como fuera de alcance.
- [ ] Nombres de endpoints, campos, códigos HTTP y formato de entrega exactamente como dice el enunciado.
- [ ] Tecnologías obligatorias del enunciado usadas.

## Funciona
- [ ] `docker compose down -v && docker compose up -d` y luego, en `prueba/`, `.\gradlew.bat clean build` → BUILD SUCCESSFUL.
- [ ] `.\gradlew.bat bootRun` arranca sin errores, Flyway aplica las migraciones y `/actuator/health` = UP.
- [ ] Flujo principal probado con `curl`/Swagger de punta a punta.

## Calidad
- [ ] `/revisar todo` ejecutado: `docs/REVISION.md` con veredicto ✅ (o ⚠️ solo con hallazgos Menores) contra `docs/CRITERIOS-REVISION.md`.
- [ ] Pruebas unitarias de reglas de negocio (feliz + bordes + errores).
- [ ] Pruebas unitarias por capa al estilo ADR-001 (casos de uso, controllers, adaptadores, dominio). Controllers con `WebTestClient.bindToController` y `Mono`/`Flux` con `StepVerifier`. Sin integración con MySQL real (riesgo R5): compensado con prueba manual del flujo principal (curl/Swagger).
- [ ] Prueba de concurrencia si hay recursos compartidos.
- [ ] Sin código muerto, `System.out`, `.block()`, TODOs olvidados ni logs DEBUG.
- [ ] `build.gradle` sin dependencias sin uso (security solo si hay auth).

## Seguridad
- [ ] Checklist de `seguridad-api` revisado.
- [ ] Sin secretos en el repositorio (`git log -p | grep -i password` revisado).

## Documentación
- [ ] README con cómo ejecutar, endpoints, arquitectura, supuestos.
- [ ] Colección `postman/*.postman_collection.json` válida, con login que guarda el token y un request por código de respuesta del contrato.
- [ ] `docs/DECISIONES.md` y `docs/RIESGOS.md` completos.
- [ ] Historial de commits limpio y descriptivo.

## Entrega
- [ ] Entregado por el medio y en el formato que pide el enunciado, antes de las 2 h 15 min.
- [ ] Guardar hora de entrega y enlace/archivo enviado.
