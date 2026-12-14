package com.ias.prueba.domain.model.analista;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** ADR-018: el token emitido no puede estar vacío y su vigencia debe ser positiva. */
class TokenAccesoTest {

    @ParameterizedTest
    @ValueSource(longs = {1, 28_800})
    void dadoVigenciaPositiva_cuandoSeCrea_entoncesConservaValorYVigencia(long vigencia) {
        // Dado: 1 es el límite inferior válido; 28800 s son las 8 h por defecto

        // Cuando
        var token = new TokenAcceso("abc.def.ghi", vigencia);

        // Entonces
        assertEquals("abc.def.ghi", token.valor());
        assertEquals(vigencia, token.expiraEnSegundos());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    void dadoVigenciaCeroONegativa_cuandoSeCrea_entoncesIllegalArgument(long vigencia) {
        // Dado: vigencia en el límite (0) o por debajo

        // Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> new TokenAcceso("abc.def.ghi", vigencia));

        // Entonces
        assertEquals("La vigencia del token debe ser positiva", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void dadoValorEnBlanco_cuandoSeCrea_entoncesIllegalArgument(String valor) {
        // Dado: valor vacío o solo espacios

        // Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> new TokenAcceso(valor, 28_800));

        // Entonces
        assertEquals("El token no puede estar vacío", ex.getMessage());
    }

    @Test
    void dadoValorNulo_cuandoSeCrea_entoncesNullPointerConNombreDelCampo() {
        // Dado
        String valor = null;

        // Cuando
        var ex = assertThrows(NullPointerException.class, () -> new TokenAcceso(valor, 28_800));

        // Entonces
        assertEquals("valor", ex.getMessage());
    }
}
