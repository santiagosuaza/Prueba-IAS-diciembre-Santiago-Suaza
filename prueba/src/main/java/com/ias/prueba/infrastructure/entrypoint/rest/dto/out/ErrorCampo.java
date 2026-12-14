package com.ias.prueba.infrastructure.entrypoint.rest.dto.out;

/** Elemento de la lista "errores" de un 400: campo en snake_case y motivo legible. */
public record ErrorCampo(String campo, String motivo) {
}
