package com.ias.prueba.domain.model.pago;

import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.model.reembolso.CambioPago;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Pago;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** RN-15 / RN-17: ResultadoEnvio.cambioPago y TransferenciaConsultada.cambioPago por cada tipo, y CambioPago.aplicarA. */
class CambioPagoPorRespuestaDelBancoTest {

    private static final Pago ENVIADO_SIN_ID = Pago.enviado(Optional.empty());

    @Test
    void dadoEnvioAceptado_cuandoSeCalculaElCambio_entoncesPagoEnProcesoEnviadoConId() {
        // Dado / Cuando
        CambioPago cambio = ResultadoEnvio.aceptada("T-1").cambioPago();

        // Entonces
        assertEquals(new CambioPago(EstadoReembolso.PAGO_EN_PROCESO, new Pago(true, Optional.of("T-1"),
                Optional.empty())), cambio);
    }

    @Test
    void dadoReferenciaRepetida_cuandoSeCalculaElCambio_entoncesPagoEnProcesoEnviadoSinId() {
        // Dado / Cuando
        CambioPago cambio = ResultadoEnvio.de(TipoResultadoEnvio.REFERENCIA_REPETIDA).cambioPago();

        // Entonces
        assertEquals(new CambioPago(EstadoReembolso.PAGO_EN_PROCESO, ENVIADO_SIN_ID), cambio);
    }

    @Test
    void dadoDatosInvalidos_cuandoSeCalculaElCambio_entoncesPagoRechazadoConMotivo() {
        // Dado / Cuando
        CambioPago cambio = ResultadoEnvio.de(TipoResultadoEnvio.DATOS_INVALIDOS).cambioPago();

        // Entonces
        assertEquals(new CambioPago(EstadoReembolso.PAGO_RECHAZADO,
                new Pago(true, Optional.empty(), Optional.of("datos_invalidos"))), cambio);
    }

    @Test
    void dadoConsultaExitosaSinIdPrevio_cuandoSeCalculaElCambio_entoncesPagadoConElIdDelBanco() {
        // Dado
        var consultada = new TransferenciaConsultada("T-9", EstadoTransferencia.EXITOSA, Optional.empty());

        // Cuando
        Optional<CambioPago> cambio = consultada.cambioPago(ENVIADO_SIN_ID);

        // Entonces
        assertEquals(Optional.of(new CambioPago(EstadoReembolso.PAGADO,
                new Pago(true, Optional.of("T-9"), Optional.empty()))), cambio);
    }

    @Test
    void dadoConsultaExitosaConIdPrevio_cuandoSeCalculaElCambio_entoncesConservaElIdDelEnvio() {
        // Dado
        var consultada = new TransferenciaConsultada("T-9", EstadoTransferencia.EXITOSA, Optional.empty());

        // Cuando
        Optional<CambioPago> cambio = consultada.cambioPago(Pago.enviado(Optional.of("T-1")));

        // Entonces
        assertEquals(Optional.of("T-1"), cambio.orElseThrow().pago().idTransferencia());
    }

    @Test
    void dadoConsultaRechazadaPorEmbargo_cuandoSeCalculaElCambio_entoncesPagoRechazadoConEseMotivo() {
        // Dado
        var consultada = new TransferenciaConsultada("T-1", EstadoTransferencia.RECHAZADA,
                Optional.of("cuenta_embargada"));

        // Cuando
        Optional<CambioPago> cambio = consultada.cambioPago(ENVIADO_SIN_ID);

        // Entonces
        assertEquals(Optional.of(new CambioPago(EstadoReembolso.PAGO_RECHAZADO,
                new Pago(true, Optional.of("T-1"), Optional.of("cuenta_embargada")))), cambio);
    }

    @Test
    void dadoConsultaEnProceso_cuandoSeCalculaElCambio_entoncesSinCambio() {
        // Dado
        var consultada = new TransferenciaConsultada("T-1", EstadoTransferencia.EN_PROCESO, Optional.empty());

        // Cuando / Entonces
        assertEquals(Optional.empty(), consultada.cambioPago(ENVIADO_SIN_ID));
    }

    @Test
    void dadoReembolsoEnPagoEnProceso_cuandoSeAplicaElCambio_entoncesCopiaConNuevoEstadoYMismaVersion() {
        // Dado
        Reembolso reembolso = unReembolso().conVersion(3).construir();
        CambioPago cambio = new CambioPago(EstadoReembolso.PAGADO, new Pago(true, Optional.of("T-1"),
                Optional.empty()));

        // Cuando
        Reembolso pagado = cambio.aplicarA(reembolso);

        // Entonces
        assertEquals(EstadoReembolso.PAGADO, pagado.estado());
        assertEquals(Optional.of("T-1"), pagado.pago().idTransferencia());
        assertEquals(3L, pagado.version());
        assertEquals(reembolso.liquidacion(), pagado.liquidacion());
    }
}
