-- Los 8 reembolsos de 4.1 ya liquidados según el oráculo (ANALISIS §4.1, ADR-012, S-10).
-- negado: valores en 0; en_revision: valores NULL (S-05). Ninguno tiene pago enviado todavía.

INSERT INTO reembolso (id, asegurado, idempotency_key, cufe, nit_prestador, cups, cantidad, diagnostico,
                       fecha_servicio, fecha_factura, fecha_radicacion, valor_pagado, decision, motivo,
                       valor_reconocido, deducible_aplicado, coaseguro, valor_a_pagar, estado, version)
VALUES (7101, 'R-205', 'carga-inicial-RE-7101', '9c41e07ab2d3f518', '900412563-1', '890302', 1, 'I10',   '2026-07-15', '2026-07-15', '2026-10-02', 160000,  'aprobado',    'cubierto',             140000, 20000,  24000,  96000,  'pago_en_proceso',  0),
       (7102, 'R-201', 'carga-inicial-RE-7102', '4fa2b9d01c7e6a33', '901118274-5', '890202', 1, 'M54.5', '2026-10-20', '2026-10-20', '2026-11-03', 250000,  'aprobado',    'cubierto',             180000, 180000, 0,      0,      'cerrado_sin_pago', 0),
       (7103, 'R-201', 'carga-inicial-RE-7103', 'b7e05c19d4a28f60', '830097145-2', '883512', 1, 'M23.2', '2026-10-28', '2026-10-29', '2026-11-05', 1200000, 'aprobado',    'cubierto',             950000, 70000,  176000, 704000, 'pago_en_proceso',  0),
       (7104, 'R-204', 'carga-inicial-RE-7104', '0d93a6f2e81b4c75', '900861320-8', '931000', 4, 'M75.1', '2026-11-04', '2026-11-04', '2026-11-09', 280000,  'aprobado',    'cubierto',             280000, 0,      28000,  252000, 'pago_en_proceso',  0),
       (7105, 'R-202', 'carga-inicial-RE-7105', 'e2c8417b06f9d3a1', '901230456-3', '881332', 1, 'K80.2', '2026-09-22', '2026-10-05', '2026-11-10', 300000,  'aprobado',    'cubierto',             220000, 0,      22000,  198000, 'pago_en_proceso',  0),
       (7106, 'R-203', 'carga-inicial-RE-7106', '5a1fd86c3e20b947', '900155782-0', '903895', 1, 'E78.0', '2026-08-10', '2026-11-02', '2026-11-12', 95000,   'negado',      'fuera_de_plazo',       0,      0,      0,      0,      'negado',           0),
       (7107, 'R-206', 'carga-inicial-RE-7107', 'c63b2e94f7a0185d', '830114906-4', '871121', 1, 'J18.9', '2026-11-08', '2026-11-08', '2026-11-13', 180000,  'en_revision', 'cups_sin_tarifa',      NULL,   NULL,   NULL,   NULL,   'en_revision',      0),
       (7108, 'R-203', 'carga-inicial-RE-7108', '7f08d5b1a4c9e236', '900861320-8', '931000', 3, 'M54.2', '2026-11-06', '2026-11-06', '2026-11-16', 210000,  'negado',      'servicio_no_cubierto', 0,      0,      0,      0,      'negado',           0);

-- Deducible consumido después de los 8 (ANALISIS §4.1): R-201 150.000 + 180.000 + 70.000; R-205 380.000 + 20.000.
UPDATE asegurado SET deducible_consumido = 400000 WHERE asegurado = 'R-201';
UPDATE asegurado SET deducible_consumido = 400000 WHERE asegurado = 'R-205';
