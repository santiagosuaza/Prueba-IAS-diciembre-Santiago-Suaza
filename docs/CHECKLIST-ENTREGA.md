# Checklist de entrega — DS-BE-20261119-a8nv

Cierre: 20:47 (2026-12-14). Inicio 19:37 · Fin de la Parte 1 20:26.

## Criterio de completitud (enunciado §10)
- [x] **Parte 1:** los 3 endpoints responden según las reglas y sus pruebas pasan con un solo comando (`cd prueba; .\gradlew.bat test`): 300 pruebas, 0 fallos (corrida de cierre, 20:47). Oráculo de RE-7101 a RE-7108 en orden, más el CUFE de RE-7103 en mayúsculas: `EvaluadorRadicacionTest` (be4161f) y `RadicarReembolsoUseCaseTest` (9537d81).
- [x] **Parte 2:** pago una sola vez (referencia fija `RE<id>`, que también es la Idempotency-Key, y pago fuera de la transacción), idempotencia de la app persistida, `FOR UPDATE` del deducible (dos POST simultáneos verificados a mano, en `docs/EVIDENCIA-PRUEBAS.md`), datos sensibles enmascarados y fuera de los logs, acceso por rol. Prueba de contrato `BancoCordilleraHttpAdapterContratoTest` (15 pruebas, f681436).
- [x] **Parte 3:** `INCIDENTE.md` con causa raíz, evidencia de los logs, hipótesis descartadas y prevención en el código (ca65e1e). `RIESGOS.md` con probabilidad, impacto, mitigación y medición (f509d36). `GUIA-EXTENSION.md` (9c18ccc).
- [x] **DECISIONES.md:** plantilla §8, las tres horas, supuestos S-01 a S-16 y decisiones D-01 a D-25 con alternativas (1ad5505, 601cf65).

## Verificación y calidad (§7)
- [x] Pruebas con un solo comando documentado en el README (8cbe6b0).
- [x] Verificación no funcional: `medirRadicacion`. POST a 6 por segundo durante 60 s con p95 de 68 ms (límite 3000 ms); GET con p95 de 28 ms (límite 300 ms); 0 errores (`docs/evidencia/medicion-radicacion.txt`, ac38e54).
- [x] Qué se probó, qué no y por qué: en `DECISIONES.md`.

## Entrega (§11)
- [x] Archivos obligatorios en la raíz: README.md, DECISIONES.md, INCIDENTE.md, RIESGOS.md y GUIA-EXTENSION.md.
- [x] Commits pequeños y descriptivos: uno por tarea, prueba, corrección y entregable.
- [x] Revisión: dos vueltas, sin bloqueantes ni mayores (0e6a6dc). Quedan aceptados m-2 (sin pruebas de los adaptadores de Asegurado y Tarifa) y m-4 (`System.out` en la herramienta de medición).
- [x] Colección Postman: `postman/reembolsos.postman_collection.json` (b73c5a0).

## Pendiente o fuera de alcance
- Simulador del banco con fallas al azar: queda "si sobra tiempo" (ADR-021). Las fallas del banco se cubren con la prueba de contrato y las pruebas del procesador.
- No hay pruebas automáticas contra MySQL real (SQL, `FOR UPDATE`, Flyway); se verificaron a mano.
- La colección Postman no se corrió completa con newman; sus casos principales se probaron con curl.
- Procesador de pagos: capacidad de unas 1,1 llamadas por segundo por pod con lote de 20. Para diciembre hay que subir `banco.lote` (R4, R17).
