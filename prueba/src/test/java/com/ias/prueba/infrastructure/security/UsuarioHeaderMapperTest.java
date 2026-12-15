package com.ias.prueba.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.NoAutenticadoException;
import com.ias.prueba.domain.model.usuario.Rol;
import com.ias.prueba.domain.model.usuario.Usuario;
import org.junit.jupiter.api.Test;

/** RN-11: el mapper traduce X-Usuario al Usuario del dominio. */
class UsuarioHeaderMapperTest {

    @Test
    void dadoElEncabezadoDeR201_cuandoSeMapea_entoncesDevuelveElAseguradoR201() {
        // Dado
        String encabezado = "asegurado:R-201";

        // Cuando
        Usuario usuario = UsuarioHeaderMapper.aUsuario(encabezado);

        // Entonces
        assertEquals(new Usuario(Rol.ASEGURADO, "R-201"), usuario);
        assertEquals("X-Usuario", UsuarioHeaderMapper.ENCABEZADO);
    }

    @Test
    void dadoUnEncabezadoConRolDesconocido_cuandoSeMapea_entoncesLanzaNoAutenticado() {
        // Dado
        String encabezado = "admin:X";

        // Cuando
        var ex = assertThrows(NoAutenticadoException.class, () -> UsuarioHeaderMapper.aUsuario(encabezado));

        // Entonces
        assertEquals("NO_AUTENTICADO", ex.codigo());
    }
}
