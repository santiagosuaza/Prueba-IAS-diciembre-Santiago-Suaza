-- Esquema del servicio de reembolsos (PLAN §1.4). InnoDB + utf8mb4.
-- Dinero en pesos enteros DECIMAL(14,0) (ADR-013). Códigos de enums en minúsculas, como en el contrato.

CREATE TABLE asegurado (
    asegurado                    VARCHAR(10)   NOT NULL,
    tipo_documento               VARCHAR(3)    NOT NULL,
    numero_documento             VARCHAR(20)   NOT NULL,
    nombre                       VARCHAR(120)  NOT NULL,
    poliza                       VARCHAR(20)   NOT NULL,
    plan                         VARCHAR(10)   NOT NULL,
    inicio_vigencia              DATE          NOT NULL,
    fin_vigencia                 DATE          NOT NULL,
    estado                       VARCHAR(10)   NOT NULL,
    deducible_consumido          DECIMAL(14,0) NOT NULL,
    deducible_consumido_anterior DECIMAL(14,0) NULL,
    tipo_cuenta                  VARCHAR(10)   NOT NULL,
    numero_cuenta                VARCHAR(20)   NOT NULL,
    CONSTRAINT pk_asegurado PRIMARY KEY (asegurado),
    CONSTRAINT ck_asegurado_plan CHECK (plan IN ('esencial', 'plus')),
    CONSTRAINT ck_asegurado_vigencia CHECK (inicio_vigencia <= fin_vigencia),
    -- RNF-04: el deducible consumido nunca supera el anual (última defensa, ADR-009)
    CONSTRAINT ck_asegurado_deducible CHECK (deducible_consumido >= 0
        AND deducible_consumido <= CASE plan WHEN 'esencial' THEN 400000 ELSE 200000 END),
    CONSTRAINT ck_asegurado_deducible_anterior CHECK (deducible_consumido_anterior IS NULL
        OR (deducible_consumido_anterior >= 0
            AND deducible_consumido_anterior <= CASE plan WHEN 'esencial' THEN 400000 ELSE 200000 END))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE tarifa (
    cups          VARCHAR(10)   NOT NULL,
    descripcion   VARCHAR(120)  NOT NULL,
    tipo_servicio VARCHAR(30)   NOT NULL,
    tarifa_unidad DECIMAL(14,0) NOT NULL,
    CONSTRAINT pk_tarifa PRIMARY KEY (cups),
    CONSTRAINT ck_tarifa_tipo CHECK (tipo_servicio IN ('consulta_especialista', 'laboratorio', 'imagenologia', 'terapia')),
    CONSTRAINT ck_tarifa_valor CHECK (tarifa_unidad > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE reembolso (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    asegurado          VARCHAR(10)   NOT NULL,
    idempotency_key    VARCHAR(100)  NOT NULL,
    -- ascii_bin: comparación sensible a mayúsculas, para que el CHECK funcione (la collation del servidor es _ci)
    cufe               VARCHAR(96)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nit_prestador      VARCHAR(15)   NOT NULL,
    cups               VARCHAR(10)   NOT NULL,   -- sin FK: puede no estar en el tarifario (RN-05)
    cantidad           INT           NOT NULL,
    diagnostico        VARCHAR(10)   NOT NULL,
    fecha_servicio     DATE          NOT NULL,
    fecha_factura      DATE          NOT NULL,
    fecha_radicacion   DATE          NOT NULL,
    valor_pagado       DECIMAL(14,0) NOT NULL,
    decision           VARCHAR(12)   NOT NULL,
    motivo             VARCHAR(200)  NOT NULL,
    valor_reconocido   DECIMAL(14,0) NULL,       -- NULL mientras está en_revision (S-05)
    deducible_aplicado DECIMAL(14,0) NULL,
    coaseguro          DECIMAL(14,0) NULL,
    valor_a_pagar      DECIMAL(14,0) NULL,
    estado             VARCHAR(20)   NOT NULL,
    pago_enviado       BOOLEAN       NOT NULL DEFAULT FALSE,
    id_transferencia   VARCHAR(40)   NULL,
    motivo_pago        VARCHAR(40)   NULL,
    version            BIGINT        NOT NULL DEFAULT 0,
    creado_en          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_reembolso PRIMARY KEY (id),
    CONSTRAINT fk_reembolso_asegurado FOREIGN KEY (asegurado) REFERENCES asegurado (asegurado),
    -- RN-01 / ADR-008: CUFE normalizado en minúsculas y único; la búsqueda es por igualdad (sin LOWER())
    CONSTRAINT ck_reembolso_cufe CHECK (cufe = LOWER(cufe)),
    CONSTRAINT uk_reembolso_cufe UNIQUE (cufe),
    -- RN-14 / ADR-007: idempotencia de la app por asegurado, sin vencimiento
    CONSTRAINT uk_reembolso_idem UNIQUE (asegurado, idempotency_key),
    CONSTRAINT ck_reembolso_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_reembolso_valor CHECK (valor_pagado > 0),
    CONSTRAINT ck_reembolso_decision CHECK (decision IN ('aprobado', 'negado', 'en_revision')),
    CONSTRAINT ck_reembolso_estado CHECK (estado IN ('negado', 'en_revision', 'cerrado_sin_pago',
        'pago_en_proceso', 'pagado', 'pago_rechazado')),
    INDEX idx_reembolso_estado (estado, id)   -- procesador de pagos (pago_en_proceso)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 AUTO_INCREMENT = 7101;
