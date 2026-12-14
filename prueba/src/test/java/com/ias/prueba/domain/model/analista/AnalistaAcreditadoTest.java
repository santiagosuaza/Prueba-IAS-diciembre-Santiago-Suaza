package com.ias.prueba.domain.model.analista;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** ADR-018: el analista acreditado exige analista y un rol no vacío (claim rol del token). */
class AnalistaAcreditadoTest {

    private static final Analista ANALISTA = new Analista("l.rendon", "AG-12");

    @Test
    void dadoAnalistaYRol_cuandoSeCrea_entoncesConservaAmbos() {
        // Dado
        String rol = "ANALISTA";

        // Cuando
        var acreditado = new AnalistaAcreditado(ANALISTA, rol);

        // Entonces
        assertEquals("l.rendon", acreditado.analista().usuario());
        assertEquals("AG-12", acreditado.analista().agencia());
        assertEquals("ANALISTA", acreditado.rol());
    }

    @Test
    void dadoAnalistaNulo_cuandoSeCrea_entoncesNullPointerConNombreDelCampo() {
        // Dado
        Analista analista = null;

        // Cuando
        var ex = assertThrows(NullPointerException.class, () -> new AnalistaAcreditado(analista, "ANALISTA"));

        // Entonces
        assertEquals("analista", ex.getMessage());
    }

    @Test
    void dadoRolNulo_cuandoSeCrea_entoncesNullPointerConNombreDelCampo() {
        // Dado
        String rol = null;

        // Cuando
        var ex = assertThrows(NullPointerException.class, () -> new AnalistaAcreditado(ANALISTA, rol));

        // Entonces
        assertEquals("rol", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t"})
    void dadoRolEnBlanco_cuandoSeCrea_entoncesIllegalArgument(String rol) {
        // Dado: rol vacío o solo espacios

        // Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> new AnalistaAcreditado(ANALISTA, rol));

        // Entonces
        assertEquals("El rol del analista no puede estar vacío", ex.getMessage());
    }
}
