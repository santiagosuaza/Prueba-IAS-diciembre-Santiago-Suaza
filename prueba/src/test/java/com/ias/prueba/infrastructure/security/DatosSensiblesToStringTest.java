package com.ias.prueba.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.pago.Transferencia;
import com.ias.prueba.domain.model.reembolso.Diagnostico;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.TransferenciaRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.RadicarReembolsoRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** T-08 / RNF-05: ningún toString que pueda terminar en un log revela diagnóstico, documento, cuenta o CUFE. */
class DatosSensiblesToStringTest {

    private static final String CUENTA = "4521889031";
    private static final String DOCUMENTO = "1036654128";

    @Test
    void dadoRequestConDiagnosticoM545_cuandoSeConvierteATexto_entoncesNoContieneDiagnosticoNiCufe() {
        // Dado
        var request = new RadicarReembolsoRequest("R-201", "b7e05c19d4a28f60", "830097145-2", "883512", 1, "M54.5",
                LocalDate.of(2026, 10, 28), LocalDate.of(2026, 10, 29), new BigDecimal("1200000"));

        // Cuando
        String texto = request.toString();

        // Entonces
        assertEquals("RadicarReembolsoRequest[asegurado=R-201, cups=883512]", texto);
        assertFalse(texto.contains("M54.5"));
        assertFalse(texto.contains("b7e05c19d4a28f60"));
    }

    @Test
    void dadoDiagnostico_cuandoSeConvierteATexto_entoncesSoloAsteriscos() {
        // Dado / Cuando
        String texto = new Diagnostico("M54.5").toString();

        // Entonces
        assertEquals("***", texto);
    }

    @Test
    void dadoDocumentoYCuenta_cuandoSeConviertenATexto_entoncesSoloUltimosCuatro() {
        // Dado
        var documento = new Documento("CC", DOCUMENTO);
        var cuenta = new Cuenta("ahorros", CUENTA);

        // Cuando / Entonces
        assertEquals("CC ******4128", documento.toString());
        assertEquals("ahorros ******9031", cuenta.toString());
    }

    @Test
    void dadoTransferenciaRequest_cuandoSeConvierteATexto_entoncesSoloLaReferencia() {
        // Dado
        var request = TransferenciaRequest.de(new Transferencia("RE7103", new Cuenta("ahorros", CUENTA),
                new Documento("CC", DOCUMENTO), new BigDecimal("704000")));

        // Cuando
        String texto = request.toString();

        // Entonces
        assertEquals("TransferenciaRequest[RE7103]", texto);
        assertFalse(texto.contains(CUENTA));
        assertFalse(texto.contains(DOCUMENTO));
    }
}
