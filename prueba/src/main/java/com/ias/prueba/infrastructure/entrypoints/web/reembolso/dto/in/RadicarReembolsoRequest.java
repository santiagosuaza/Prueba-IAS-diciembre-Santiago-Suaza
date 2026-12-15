package com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuerpo del POST /reembolsos (RF-01). Solo valida forma; las reglas de negocio están en el dominio. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RadicarReembolsoRequest(
        @JsonProperty("asegurado") @NotBlank @Pattern(regexp = "^R-\\d{1,9}$") String asegurado,
        @JsonProperty("cufe") @NotBlank @Pattern(regexp = "^[0-9a-fA-F]{16,96}$") String cufe,
        @JsonProperty("nit_prestador") @NotBlank @Pattern(regexp = "^\\d{9}-\\d$") String nitPrestador,
        @JsonProperty("cups") @NotBlank @Pattern(regexp = "^\\d{6}$") String cups,
        @JsonProperty("cantidad") @NotNull @Positive @Max(100) Integer cantidad,
        @JsonProperty("diagnostico") @NotBlank @Pattern(regexp = "^[A-Z]\\d{2}(\\.[0-9A-Z]{1,4})?$")
        String diagnostico,
        @JsonProperty("fecha_servicio") @NotNull @PastOrPresent LocalDate fechaServicio,
        @JsonProperty("fecha_factura") @NotNull @PastOrPresent LocalDate fechaFactura,
        @JsonProperty("valor_pagado") @NotNull @Positive @Digits(integer = 12, fraction = 0) BigDecimal valorPagado) {

    /** Sin diagnóstico ni CUFE completo: el request nunca debe llegar entero a los logs (RNF-05). */
    @Override
    public String toString() {
        return "RadicarReembolsoRequest[asegurado=" + asegurado + ", cups=" + cups + "]";
    }
}
