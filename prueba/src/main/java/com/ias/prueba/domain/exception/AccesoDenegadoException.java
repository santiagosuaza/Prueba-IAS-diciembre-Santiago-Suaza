package com.ias.prueba.domain.exception;

/** RN-11: el rol o el asegurado no tienen permiso para la operación (403). */
public class AccesoDenegadoException extends NegocioException {

    public AccesoDenegadoException() {
        super("ACCESO_DENEGADO", "No tiene permiso para esta operación");
    }
}
