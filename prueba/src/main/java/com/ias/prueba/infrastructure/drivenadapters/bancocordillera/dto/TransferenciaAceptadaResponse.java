package com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 202 del POST: {id_transferencia, estado}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TransferenciaAceptadaResponse(
        @JsonProperty("id_transferencia") String idTransferencia,
        @JsonProperty("estado") String estado) {
}
