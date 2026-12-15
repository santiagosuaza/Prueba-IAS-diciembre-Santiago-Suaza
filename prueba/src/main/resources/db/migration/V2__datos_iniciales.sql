-- Datos de 4.1 del enunciado: asegurados con su deducible INICIAL y el tarifario.

INSERT INTO asegurado (asegurado, tipo_documento, numero_documento, nombre, poliza, plan, inicio_vigencia, fin_vigencia,
                       estado, deducible_consumido, deducible_consumido_anterior, tipo_cuenta, numero_cuenta)
VALUES ('R-201', 'CC', '1036654128', 'Natalia Andrea Gómez Restrepo', 'PS-44102', 'esencial', '2026-03-01', '2027-02-28', 'activo',  150000, 400000, 'ahorros',   '4521889031'),
       ('R-202', 'CC', '71789345',   'Hernán Darío Zapata Vélez',     'PS-44310', 'plus',     '2026-10-01', '2027-09-30', 'activo',  0,      200000, 'corriente', '0187334520'),
       ('R-203', 'CC', '1017245890', 'Carolina Mejía Arango',         'PS-45021', 'esencial', '2026-06-15', '2027-06-14', 'activo',  380000, NULL,   'ahorros',   '3009126684'),
       ('R-204', 'CC', '43567812',   'Luz Elena Cardona Ortiz',       'PS-43876', 'plus',     '2025-12-01', '2026-11-30', 'activo',  200000, 120000, 'ahorros',   '7720045193'),
       ('R-205', 'CC', '1128440391', 'Mateo Alejandro Ruiz Sánchez',  'PS-42990', 'esencial', '2025-08-01', '2026-07-31', 'vencido', 380000, NULL,   'ahorros',   '1290377418'),
       ('R-206', 'CC', '1000378452', 'Isabela Torres Quintero',       'PS-45330', 'plus',     '2026-09-01', '2027-08-31', 'activo',  0,      NULL,   'ahorros',   '5603318827');

INSERT INTO tarifa (cups, descripcion, tipo_servicio, tarifa_unidad)
VALUES ('890202', 'Consulta de primera vez por medicina especializada', 'consulta_especialista', 180000),
       ('890302', 'Consulta de control por medicina especializada',     'consulta_especialista', 140000),
       ('883512', 'Resonancia magnética de rodilla',                    'imagenologia',          950000),
       ('881332', 'Ecografía de abdomen total',                         'imagenologia',          220000),
       ('903895', 'Perfil lipídico',                                    'laboratorio',           85000),
       ('931000', 'Sesión de terapia física integral',                  'terapia',               70000);
