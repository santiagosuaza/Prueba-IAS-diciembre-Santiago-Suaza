-- Semilla del Anexo B. celular y correo no vienen en la semilla (S-11).
INSERT INTO asociado (id, tipo_documento, documento, nombres, pagadora_id, fecha_ingreso, tipo_contrato,
                      salario_neto, descuentos_vigentes)
VALUES ('ASO-0001', 'CC', '1020456789', 'Natalia Ospina Cárdenas', 'PAG-02', '2024-06-01', 'INDEFINIDO', 4200000, 950000),
       ('ASO-0002', 'CC', '43871220',   'Ruth Elena Montoya',      'PAG-01', '2026-03-15', 'INDEFINIDO', 3100000, 0),
       ('ASO-0003', 'CE', '998812',     'Iván Dario Pérez Lugo',   'PAG-03', '2021-08-02', 'INDEFINIDO', 5600000, 2300000),
       ('ASO-0004', 'CC', '71338904',   'Hernán Castaño Ruiz',     'PAG-04', '2019-02-01', 'FIJO',       2650000, 400000),
       ('ASO-0005', 'PA', 'AQ552190',   'Daniela Suárez Peña',     'PAG-03', '2026-09-01', 'FIJO',       2900000, 150000);

-- Solicitudes del Anexo B. La oferta se calcula con las mismas reglas del dominio (S-20):
-- cuota francesa (RN-05), seguro 0,35 por mil (RN-06), cuota total y total (RN-07), compromiso y advertencia (RN-08).
-- radicada se guarda en UTC (-05:00 → +5 h); vence = fecha en Bogotá + 10 días (RN-10).
INSERT INTO solicitud (id, asociado_id, agencia, analista, pagadora_id, monto, plazo_meses, segmento_aplicado,
                       tasa_mensual, cuota_capital_interes, seguro_vida_deudor, cuota_total, total_a_pagar,
                       compromiso, advertencias, radicada, vence)
SELECT c.id, c.asociado_id, c.agencia, c.analista, a.pagadora_id, c.monto, c.plazo, c.segmento, c.tasa,
       c.cuota, c.seguro, c.cuota + c.seguro, (c.cuota + c.seguro) * c.plazo,
       ROUND((a.descuentos_vigentes + c.cuota + c.seguro) / a.salario_neto, 4),
       CASE WHEN a.descuentos_vigentes + c.cuota + c.seguro > a.salario_neto * 0.40 THEN 'COMPROMISO_ALTO' ELSE '' END,
       c.radicada, c.vence
FROM (SELECT s.*,
             ROUND(s.monto * s.tasa * POW(1 + s.tasa, s.plazo) / (POW(1 + s.tasa, s.plazo) - 1)) AS cuota,
             ROUND(s.monto * 0.35 / 1000) AS seguro
      FROM (SELECT 'SOL-26-003987' AS id, 'ASO-0004' AS asociado_id, 'AG-03' AS agencia, 'm.quintero' AS analista,
                   8000000 AS monto, 12 AS plazo, 'A' AS segmento, 0.0110 AS tasa,
                   '2026-11-20 14:05:00' AS radicada, '2026-11-30' AS vence
            UNION ALL
            SELECT 'SOL-26-003988', 'ASO-0002', 'AG-07', 'p.vargas', 12000000, 24, 'B', 0.0145,
                   '2026-12-01 13:21:00', '2026-12-11'
            UNION ALL
            SELECT 'SOL-26-003989', 'ASO-0001', 'AG-12', 'l.rendon', 20000000, 36, 'B', 0.0145,
                   '2026-12-01 13:47:00', '2026-12-11') AS s) AS c
JOIN asociado a ON a.id = c.asociado_id;
