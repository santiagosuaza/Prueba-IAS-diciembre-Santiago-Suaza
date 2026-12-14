---
name: analizar-reto
description: Usar al recibir el enunciado de la prueba técnica, antes de escribir código. Extrae requisitos literales, reglas de negocio, supuestos, entregables y criterios de evaluación, y produce un plan con tiempos.
---

# Analizar el reto

Objetivo: entender el **negocio** y cumplir el enunciado **al pie de la letra**. La sustentación evalúa dominio del contexto de negocio.

## Pasos
1. Leer el enunciado completo y cualquier archivo de preparación. Si hay archivo de preparación, ejecutarlo primero (cuenta dentro de las 2 h 15 min).
2. Crear `docs/ANALISIS.md` con estas secciones:
   - **Contexto de negocio** (3–5 líneas): quién es el usuario, qué problema resuelve, por qué importa.
   - **Glosario**: términos del dominio tal como aparecen en el enunciado.
   - **Requisitos funcionales** numerados `RF-01…` citando la frase literal del enunciado.
   - **Reglas de negocio** `RN-01…` (validaciones, cálculos, estados, límites). Para cada una: ejemplo concreto de entrada → salida esperada.
   - **Requisitos no funcionales** `RNF-01…` (rendimiento, concurrencia, seguridad, formato de entrega, tecnologías obligatorias).
   - **Entregables exactos**: repositorio, formato, nombre de archivos, endpoints, colecciones Postman, scripts, README… lo que diga el texto.
   - **Ambigüedades y supuestos**: lo que no está claro + supuesto tomado + justificación. (Si aún no ha iniciado la prueba, sugerir escribir al arquitecto.)
   - **Fuera de alcance**: lo que conscientemente NO se hará.
3. Mapear cada requisito a la competencia evaluada (diseño, pruebas, seguridad, datos, documentación, riesgo) para no dejar ninguna sin evidencia.
4. Plan de trabajo con bloques de tiempo y orden por valor: primero el flujo principal de punta a punta (camino feliz + pruebas), luego reglas secundarias, luego extras.
5. Mostrar el análisis al usuario y **pedir confirmación** antes de pasar al diseño.

## Señales de alerta a revisar
- Palabras “debe”, “obligatorio”, “únicamente”, “no se permite”, nombres exactos de endpoints/campos/códigos HTTP.
- Operaciones con dinero, inventario, cupos o saldos → riesgo de concurrencia (ver `concurrencia-redis-cache`).
- Datos personales → seguridad y minimización de datos (ver `seguridad-api`).
- Volúmenes grandes o “tiempo de respuesta” → índices, paginación, complejidad algorítmica.
