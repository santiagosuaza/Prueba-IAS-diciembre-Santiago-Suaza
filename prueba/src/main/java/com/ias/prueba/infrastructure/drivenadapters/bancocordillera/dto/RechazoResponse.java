package com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 422 del POST: {motivo: referencia_repetida | datos_invalidos}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RechazoResponse(@JsonProperty("motivo") String motivo) {
}
