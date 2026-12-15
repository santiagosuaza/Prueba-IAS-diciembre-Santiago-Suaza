package com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Elemento de la lista del GET /pagos/v2/transferencias?referencia_cliente=. motivo solo si fue rechazada. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TransferenciaConsultadaResponse(
        @JsonProperty("id_transferencia") String idTransferencia,
        @JsonProperty("referencia_cliente") String referenciaCliente,
        @JsonProperty("estado") String estado,
        @JsonProperty("motivo") String motivo) {
}
