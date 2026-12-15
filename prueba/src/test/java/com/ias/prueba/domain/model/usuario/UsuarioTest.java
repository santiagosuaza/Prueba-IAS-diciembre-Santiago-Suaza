package com.ias.prueba.domain.model.usuario;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.NoAutenticadoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** RN-11: identidad por X-Usuario (rol:codigo) y reglas de acceso. */
class UsuarioTest {

    @ParameterizedTest(name = "\"{0}\" -> {1} {2}")
    @CsvSource({
            "asegurado:R-201,     ASEGURADO,   R-201",
            "auditor:AM-07,       AUDITOR,     AM-07",
            "operaciones:OP-02,   OPERACIONES, OP-02",
            "'  asegurado:R-201 ', ASEGURADO,  R-201"
    })
    void dadoUnEncabezadoValido_cuandoSeParsea_entoncesDevuelveRolYCodigo(String encabezado, Rol rol, String codigo) {
        // Dado: el encabezado

        // Cuando
        Usuario usuario = Usuario.desdeEncabezado(encabezado);

        // Entonces
        assertEquals(new Usuario(rol, codigo), usuario);
    }

    @ParameterizedTest(name = "\"{0}\" -> 401")
    @NullAndEmptySource
    @ValueSource(strings = {"R-201", "admin:X", "ASEGURADO:R-201", "asegurado:", ":R-201", "asegurado:R 201",
            "asegurado:R-201:extra", "asegurado:R-2010000000000000000000"})
    void dadoUnEncabezadoAusenteOMalFormado_cuandoSeParsea_entoncesLanzaNoAutenticadoConCodigoYMensaje(
            String encabezado) {
        // Dado: el encabezado

        // Cuando
        var ex = assertThrows(NoAutenticadoException.class, () -> Usuario.desdeEncabezado(encabezado));

        // Entonces
        assertEquals("NO_AUTENTICADO", ex.codigo());
        assertEquals("Usuario no autenticado", ex.getMessage());
    }

    @Test
    void dadoUnAseguradoQueRadicaParaSiMismo_cuandoSeExigeAseguradoPropio_entoncesSePermite() {
        // Dado
        Usuario usuario = new Usuario(Rol.ASEGURADO, "R-201");

        // Cuando / Entonces
        assertDoesNotThrow(() -> usuario.exigirAseguradoPropio("R-201"));
    }

    @ParameterizedTest(name = "{0}:{1} radicando para R-201 -> 403")
    @CsvSource({"ASEGURADO, R-202", "AUDITOR, AM-07", "OPERACIONES, R-201"})
    void dadoOtroAseguradoUOtroRol_cuandoSeExigeAseguradoPropio_entoncesLanzaAccesoDenegado(Rol rol, String codigo) {
        // Dado
        Usuario usuario = new Usuario(rol, codigo);

        // Cuando
        var ex = assertThrows(AccesoDenegadoException.class, () -> usuario.exigirAseguradoPropio("R-201"));

        // Entonces
        assertEquals("ACCESO_DENEGADO", ex.codigo());
        assertEquals("No tiene permiso para esta operación", ex.getMessage());
    }

    @Test
    void dadoUnAuditor_cuandoSeExigeAuditor_entoncesSePermite() {
        // Dado
        Usuario auditor = new Usuario(Rol.AUDITOR, "AM-07");

        // Cuando / Entonces
        assertDoesNotThrow(auditor::exigirAuditor);
    }

    @ParameterizedTest(name = "{0} exigiendo auditor -> 403")
    @CsvSource({"ASEGURADO", "OPERACIONES"})
    void dadoUnRolDistintoDeAuditor_cuandoSeExigeAuditor_entoncesLanzaAccesoDenegado(Rol rol) {
        // Dado
        Usuario usuario = new Usuario(rol, "X-1");

        // Cuando
        var ex = assertThrows(AccesoDenegadoException.class, usuario::exigirAuditor);

        // Entonces
        assertEquals("ACCESO_DENEGADO", ex.codigo());
    }
}
