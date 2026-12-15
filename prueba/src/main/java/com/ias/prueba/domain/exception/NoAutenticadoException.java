package com.ias.prueba.domain.exception;

/** Falta el encabezado X-Usuario, está mal formado o trae un rol desconocido (401). */
public class NoAutenticadoException extends NegocioException {

    public NoAutenticadoException() {
        super("NO_AUTENTICADO", "Usuario no autenticado");
    }
}
