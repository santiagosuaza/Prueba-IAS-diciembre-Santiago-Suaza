package com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Asociado del Anexo C. Los enums llegan como texto con @Pattern para que el 400 nombre el campo. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AsociadoRequest(
        @NotBlank @Pattern(regexp = "CC|CE|PA", message = "debe ser CC, CE o PA") String tipoDocumento,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9]{4,20}", message = "debe tener de 4 a 20 letras o números")
        String documento,
        @NotBlank @Size(max = 120) String nombres,
        @NotBlank @Pattern(regexp = "\\d{10}", message = "debe tener 10 dígitos") String celular,
        @NotBlank @Email @Size(max = 120) String correo,
        @NotBlank @Pattern(regexp = "PAG-\\d{2}", message = "debe tener el formato PAG-NN") String pagadoraId,
        @NotNull @PastOrPresent LocalDate fechaIngreso,
        @NotBlank @Pattern(regexp = "INDEFINIDO|FIJO", message = "debe ser INDEFINIDO o FIJO") String tipoContrato,
        @NotNull @Positive Long salarioNeto,
        @NotNull @PositiveOrZero Long descuentosVigentes) {

    /** R9: sin documento, celular, correo ni salario. */
    @Override
    public String toString() {
        return "AsociadoRequest[tipoDocumento=" + tipoDocumento + ", pagadoraId=" + pagadoraId + "]";
    }
}
