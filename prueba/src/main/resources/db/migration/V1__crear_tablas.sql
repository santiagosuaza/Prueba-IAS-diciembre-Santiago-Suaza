-- Dos entidades del enunciado (asociado y solicitud) + consecutivos atómicos para los ids (ADR-010).
CREATE TABLE asociado (
    id                  VARCHAR(12)  NOT NULL,
    tipo_documento      VARCHAR(2)   NOT NULL,
    documento           VARCHAR(20)  NOT NULL,
    nombres             VARCHAR(120) NOT NULL,
    celular             VARCHAR(10)  NULL,
    correo              VARCHAR(120) NULL,
    pagadora_id         VARCHAR(10)  NOT NULL,
    fecha_ingreso       DATE         NOT NULL,
    tipo_contrato       VARCHAR(10)  NOT NULL,
    salario_neto        BIGINT       NOT NULL,
    descuentos_vigentes BIGINT       NOT NULL,
    creado_en           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_asociado PRIMARY KEY (id),
    CONSTRAINT uk_asociado_documento UNIQUE (tipo_documento, documento),
    CONSTRAINT ck_asociado_tipo_documento CHECK (tipo_documento IN ('CC', 'CE', 'PA')),
    CONSTRAINT ck_asociado_tipo_contrato CHECK (tipo_contrato IN ('INDEFINIDO', 'FIJO')),
    CONSTRAINT ck_asociado_salario CHECK (salario_neto > 0),
    CONSTRAINT ck_asociado_descuentos CHECK (descuentos_vigentes >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- La solicitud guarda la foto de la oferta (S-14). El estado no se guarda: se calcula al consultar (S-07).
CREATE TABLE solicitud (
    id                    VARCHAR(16)  NOT NULL,
    asociado_id           VARCHAR(12)  NOT NULL,
    agencia               VARCHAR(10)  NOT NULL,
    analista              VARCHAR(60)  NOT NULL,
    pagadora_id           VARCHAR(10)  NOT NULL,
    monto                 BIGINT       NOT NULL,
    plazo_meses           INT          NOT NULL,
    segmento_aplicado     CHAR(1)      NOT NULL,
    tasa_mensual          DECIMAL(6,4) NOT NULL,
    cuota_capital_interes BIGINT       NOT NULL,
    seguro_vida_deudor    BIGINT       NOT NULL,
    cuota_total           BIGINT       NOT NULL,
    total_a_pagar         BIGINT       NOT NULL,
    compromiso            DECIMAL(5,4) NOT NULL,
    advertencias          VARCHAR(200) NOT NULL DEFAULT '',
    radicada              DATETIME(6)  NOT NULL COMMENT 'UTC',
    vence                 DATE         NOT NULL COMMENT 'Fecha en America/Bogota',
    CONSTRAINT pk_solicitud PRIMARY KEY (id),
    CONSTRAINT fk_solicitud_asociado FOREIGN KEY (asociado_id) REFERENCES asociado (id),
    INDEX ix_solicitud_asociado (asociado_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Consecutivos: AUTO_INCREMENT es atómico entre las 4 instancias. Siguen después de la semilla.
CREATE TABLE consecutivo_solicitud (
    numero    BIGINT      NOT NULL AUTO_INCREMENT,
    creado_en DATETIME(6) NOT NULL,
    CONSTRAINT pk_consecutivo_solicitud PRIMARY KEY (numero)
) ENGINE = InnoDB AUTO_INCREMENT = 3990;

CREATE TABLE consecutivo_asociado (
    numero    BIGINT      NOT NULL AUTO_INCREMENT,
    creado_en DATETIME(6) NOT NULL,
    CONSTRAINT pk_consecutivo_asociado PRIMARY KEY (numero)
) ENGINE = InnoDB AUTO_INCREMENT = 6;
