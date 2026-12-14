---
name: documentacion-entrega
description: Usar al hacer commits, documentar decisiones o riesgos, escribir el README y preparar la entrega final del reto. Garantiza trazabilidad y que otro desarrollador pueda ejecutar, entender y evolucionar la solución.
---

# Documentación, gestión de cambios y entrega

## Commits (trazables)
- Conventional Commits en español: `feat(reserva): crear reserva con validación de cupo`, `test(reserva): concurrencia sobre cupo`, `fix:`, `refactor:`, `docs:`, `chore:`.
- Un commit por paso lógico (≈ cada 15–20 min). Referenciar el requisito: `feat(pedido): RF-03 cancelar pedido`.
- Nunca commitear `.env`, `build/`, `.gradle/`, credenciales.

## Archivos obligatorios
1. **README.md** (en la raíz del proyecto):
   - Descripción del negocio en 3–5 líneas.
   - Requisitos previos (Java 21, Docker; Gradle viene con el wrapper) y **cómo ejecutar** en ≤ 5 comandos copiables.
   - Cómo correr las pruebas.
   - Endpoints (tabla método/ruta/descripción/códigos) + enlace a Swagger UI + ejemplos `curl`.
   - Arquitectura (diagrama Mermaid corto de paquetes/capas, mencionando que es reactiva: WebFlux + R2DBC) y modelo de datos (diagrama ER Mermaid).
   - Supuestos tomados y lo que quedó fuera de alcance.
   - Mapa de requisitos `RF/RN` → clase / prueba que lo cubre.
2. **docs/DECISIONES.md** (formato ADR breve por decisión): Contexto · Decisión · Alternativas · Consecuencias.
3. **docs/RIESGOS.md**: riesgo · probabilidad/impacto · mitigación aplicada · mitigación futura (ver plantilla).
4. Colección de ejemplos (`docs/requests.http` o Postman) si el enunciado lo pide o ayuda a la revisión.

## Antes de entregar
Seguir `docs/CHECKLIST-ENTREGA.md` completo. El entregable debe arrancar en una máquina limpia con: `docker compose up -d` y, en `prueba/`, `./gradlew bootRun` (`.\gradlew.bat bootRun` en Windows).
Cumplir exactamente el formato de entrega del enunciado (repositorio, nombre, rama, zip, correo…).
