package com.ias.prueba.domain.exception;

import java.util.Objects;

/**
 * Usuario inexistente o clave incorrecta en el inicio de sesión. El mensaje es el mismo en ambos casos para no
 * revelar qué usuarios existen. Se responde 401.
 */
public class CredencialesInvalidasException extends NegocioException {

    public static final String MENSAJE = "Usuario o clave incorrectos";

    private final String usuario;

    public CredencialesInvalidasException(String usuario) {
        super(MENSAJE);
        this.usuario = Objects.requireNonNull(usuario, "usuario");
    }

    public String getUsuario() {
        return usuario;
    }
}
