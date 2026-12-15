package com.ias.prueba.domain.model.reembolso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** RN-01 / S-01: CUFE de 16 a 96 hexadecimales, normalizado a minúsculas. */
class CufeTest {

    @Test
    void dadoElCufeDeRe7103EnMayusculas_cuandoSeCompara_entoncesEsIgualAlMinusculo() {
        // Dado
        Cufe mayusculas = Cufe.de("B7E05C19D4A28F60");

        // Cuando
        Cufe minusculas = Cufe.de("b7e05c19d4a28f60");

        // Entonces
        assertEquals(minusculas, mayusculas);
        assertEquals("b7e05c19d4a28f60", mayusculas.valor());
        assertEquals(minusculas.hashCode(), mayusculas.hashCode());
    }

    @ParameterizedTest(name = "longitud {0} es válida")
    @ValueSource(ints = {16, 96})
    void dadoUnCufeEnElLimiteDeLongitud_cuandoSeCrea_entoncesSeAcepta(int longitud) {
        // Dado
        String valor = "A".repeat(longitud);

        // Cuando
        Cufe cufe = Cufe.de(valor);

        // Entonces
        assertEquals("a".repeat(longitud), cufe.valor());
    }

    @ParameterizedTest(name = "\"{0}\" es inválido")
    @CsvSource({"xyz", "''", "b7e05c19d4a28f6", "g7e05c19d4a28f60", "b7e05c19 d4a28f60"})
    void dadoUnCufeMalFormado_cuandoSeCrea_entoncesLanzaReglaNegocioConCodigoYMensaje(String valor) {
        // Dado: el valor

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, () -> Cufe.de(valor));

        // Entonces
        assertEquals("CUFE_INVALIDO", ex.codigo());
        assertEquals("El CUFE debe tener de 16 a 96 caracteres hexadecimales", ex.getMessage());
    }

    @Test
    void dadoUnCufeDe97Caracteres_cuandoSeCrea_entoncesLanzaReglaNegocio() {
        // Dado
        String valor = "a".repeat(97);

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, () -> Cufe.de(valor));

        // Entonces
        assertEquals("CUFE_INVALIDO", ex.codigo());
    }

    @Test
    void dadoUnCufe_cuandoSeConvierteATexto_entoncesSoloMuestraLosPrimeros8() {
        // Dado
        Cufe cufe = Cufe.de("b7e05c19d4a28f60");

        // Cuando
        String texto = cufe.toString();

        // Entonces
        assertEquals("b7e05c19...", texto);
        assertFalse(texto.contains("d4a28f60"));
    }
}
