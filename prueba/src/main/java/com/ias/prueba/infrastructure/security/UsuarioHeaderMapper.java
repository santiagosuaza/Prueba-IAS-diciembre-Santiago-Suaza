package com.ias.prueba.infrastructure.security;

import com.ias.prueba.domain.model.usuario.Usuario;

/**
 * Autenticación simulada del enunciado (ADR-004): traduce el encabezado X-Usuario al Usuario del dominio.
 * Si mañana la identidad viene de un JWT, solo cambia esta clase.
 */
public final class UsuarioHeaderMapper {

    public static final String ENCABEZADO = "X-Usuario";

    private UsuarioHeaderMapper() {
    }

    public static Usuario aUsuario(String encabezado) {
        return Usuario.desdeEncabezado(encabezado);
    }
}
