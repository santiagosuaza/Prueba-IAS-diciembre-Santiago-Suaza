package com.ias.prueba.infrastructure.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Me-L2: el secreto HS256 no debe aparecer en el toString (logs o errores de binding). */
class SeguridadPropertiesTest {

    private static final String SECRETO = "secreto-de-pruebas-de-al-menos-32-bytes!!";

    @Test
    void dadoJwtConSecreto_cuandoSeConvierteATexto_entoncesSecretoEnmascarado() {
        // Dado
        var jwt = new SeguridadProperties.Jwt(SECRETO, 8);

        // Cuando
        String texto = jwt.toString();

        // Entonces
        assertFalse(texto.contains(SECRETO));
        assertEquals("Jwt[secreto=****, vigenciaHoras=8]", texto);
    }

    @Test
    void dadoPropiedadesCompletas_cuandoSeConviertenATexto_entoncesNoIncluyenSecreto() {
        // Dado
        var propiedades = new SeguridadProperties(new SeguridadProperties.Jwt(SECRETO, 8), List.of());

        // Cuando
        String texto = propiedades.toString();

        // Entonces
        assertFalse(texto.contains(SECRETO));
    }
}
