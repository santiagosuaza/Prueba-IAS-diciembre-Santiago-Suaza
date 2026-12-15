package com.ias.prueba.domain.model.pago;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.re7107EnRevision;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.reembolso.CambioPago;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Pago;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** T-07 / RN-15: referencia válida para el banco, valor positivo, toString enmascarado y CambioPago. */
class TransferenciaTest {

    private static final Cuenta CUENTA = new Cuenta("ahorros", "4521889031");
    private static final Documento DOCUMENTO = new Documento("CC", "1036654128");

    private static Transferencia transferencia(String referencia, String valor) {
        return new Transferencia(referencia, CUENTA, DOCUMENTO, new BigDecimal(valor));
    }

    @Test
    void dadoRe7103ConTitular_cuandoSeCreaLaTransferencia_entoncesReferenciaRE7103YValorAPagar() {
        // Dado
        Reembolso reembolso = unReembolso().construir();

        // Cuando
        Transferencia t = Transferencia.para(reembolso, unAsegurado().construir());

        // Entonces
        assertEquals("RE7103", t.referenciaCliente());
        assertEquals(new BigDecimal("704000"), t.valor());
        assertEquals(CUENTA, t.cuentaDestino());
    }

    @Test
    void dadoReembolsoSinLiquidacion_cuandoSeCreaLaTransferencia_entoncesIllegalState() {
        // Dado
        Reembolso enRevision = re7107EnRevision().construir();

        // Cuando
        var ex = assertThrows(IllegalStateException.class,
                () -> Transferencia.para(enRevision, unAsegurado().construir()));

        // Entonces
        assertEquals("Reembolso sin liquidación", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"RE-7103", "", "RE7103RE7103RE7103RE7", "RE 7103"})
    void dadoReferenciaInvalida_cuandoSeCrea_entoncesIllegalArgument(String referencia) {
        // Dado / Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> transferencia(referencia, "704000"));

        // Entonces
        assertEquals("referencia_cliente inválida para el banco", ex.getMessage());
    }

    @Test
    void dadoReferenciaDeVeinteCaracteres_cuandoSeCrea_entoncesSeAcepta() {
        // Dado / Cuando
        Transferencia t = transferencia("RE123456789012345678", "1");

        // Entonces
        assertEquals(20, t.referenciaCliente().length());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void dadoValorNoPositivo_cuandoSeCrea_entoncesIllegalArgument(String valor) {
        // Dado / Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> transferencia("RE7103", valor));

        // Entonces
        assertEquals("El valor de la transferencia debe ser mayor que 0", ex.getMessage());
    }

    @Test
    void dadoUnaTransferencia_cuandoSeConvierteATexto_entoncesNoIncluyeCuentaNiDocumentoCompletos() {
        // Dado
        Transferencia t = transferencia("RE7103", "704000");

        // Cuando
        String texto = t.toString();

        // Entonces
        assertEquals("Transferencia[RE7103, cuenta=******9031]", texto);
        assertFalse(texto.contains("4521889031"));
        assertFalse(texto.contains("1036654128"));
    }

    @Test
    void dadoReembolsoPagado_cuandoSeAplicaUnCambioDePago_entoncesConflictoReembolsoNoEnPago() {
        // Dado
        Reembolso pagado = unReembolso().conEstado(EstadoReembolso.PAGADO).construir();
        CambioPago cambio = new CambioPago(EstadoReembolso.PAGADO, Pago.enviado(Optional.of("T-1")));

        // Cuando
        var ex = assertThrows(ConflictoException.class, () -> cambio.aplicarA(pagado));

        // Entonces
        assertEquals("REEMBOLSO_NO_EN_PAGO", ex.codigo());
        assertEquals("El reembolso no está en pago_en_proceso", ex.getMessage());
    }

    @Test
    void dadoRechazadaSinMotivo_cuandoSeCalculaElCambio_entoncesMotivoPorDefectoRechazada() {
        // Dado
        var consultada = new TransferenciaConsultada("T-1", EstadoTransferencia.RECHAZADA, Optional.empty());

        // Cuando
        Optional<CambioPago> cambio = consultada.cambioPago(Pago.enviado(Optional.empty()));

        // Entonces
        assertEquals(Optional.of(new CambioPago(EstadoReembolso.PAGO_RECHAZADO,
                new Pago(true, Optional.of("T-1"), Optional.of("rechazada")))), cambio);
    }
}
