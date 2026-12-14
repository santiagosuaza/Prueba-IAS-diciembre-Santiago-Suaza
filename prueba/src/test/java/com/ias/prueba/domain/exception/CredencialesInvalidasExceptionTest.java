package com.ias.prueba.domain.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** ADR-018: mismo mensaje para usuario inexistente y clave incorrecta; el usuario se guarda solo para el log. */
class CredencialesInvalidasExceptionTest {

    @ParameterizedTest
    @ValueSource(strings = {"l.rendon", "no.existe"})
    void dadoCualquierUsuario_cuandoSeCrea_entoncesMensajeGenericoYConservaUsuario(String usuario) {
        // Dado: un usuario que existe y otro que no

        // Cuando
        var ex = new CredencialesInvalidasException(usuario);

        // Entonces
        assertEquals("Usuario o clave incorrectos", ex.getMessage());
        assertEquals(usuario, ex.getUsuario());
    }

    @Test
    void dadoUsuarioNulo_cuandoSeCrea_entoncesNullPointerConNombreDelCampo() {
        // Dado
        String usuario = null;

        // Cuando
        var ex = assertThrows(NullPointerException.class, () -> new CredencialesInvalidasException(usuario));

        // Entonces
        assertEquals("usuario", ex.getMessage());
    }
}
