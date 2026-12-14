package com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Cuerpo de POST /solicitudes (Anexo C). Los rangos de monto y plazo los valida el dominio (RN-02, ADR-016). */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RadicarSolicitudRequest(
        @Valid @NotNull AsociadoRequest asociado,
        @NotNull @Positive Long monto,
        @NotNull @Positive Integer plazoMeses) {
}
