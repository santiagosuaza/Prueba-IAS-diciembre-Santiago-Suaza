package com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.re7107EnRevision;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ias.prueba.application.usecase.reembolso.DetalleReembolso;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.DetalleReembolsoResponse;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** T-05 / RN-12: el GET enmascara documento y cuenta y solo muestra el diagnóstico a quien puede verlo. */
class DetalleReembolsoRestMapperTest {

    private static Reembolso re7103ConDiagnostico() {
        return unReembolso().conSolicitud(unaSolicitud().conDiagnostico("M54.5").construir()).construir();
    }

    @Test
    void dadoOperacionesSinPermisoDeDiagnostico_cuandoSeMapea_entoncesSinDiagnosticoYDatosEnmascarados() {
        // Dado
        var detalle = new DetalleReembolso(re7103ConDiagnostico(), unAsegurado().construir(), false);

        // Cuando
        DetalleReembolsoResponse r = DetalleReembolsoRestMapper.aResponse(detalle);

        // Entonces
        assertNull(r.diagnostico());
        assertEquals("RE-7103", r.reembolso());
        assertEquals("******4128", r.documento());
        assertEquals("******9031", r.pago().cuentaDestino());
        assertEquals("ahorros", r.pago().tipoCuenta());
        assertEquals("pago_en_proceso", r.estado());
        assertEquals("aprobado", r.decision());
    }

    @Test
    void dadoAuditorConPermisoDeDiagnostico_cuandoSeMapea_entoncesIncluyeElDiagnostico() {
        // Dado
        var detalle = new DetalleReembolso(re7103ConDiagnostico(), unAsegurado().construir(), true);

        // Cuando
        DetalleReembolsoResponse r = DetalleReembolsoRestMapper.aResponse(detalle);

        // Entonces
        assertEquals("M54.5", r.diagnostico());
    }

    @Test
    void dadoReembolsoConPago_cuandoSeMapea_entoncesLiquidacionYReferenciaCampoACampo() {
        // Dado
        Reembolso pagado = unReembolso().enviado("T-1").conEstado(EstadoReembolso.PAGADO).construir();
        var detalle = new DetalleReembolso(pagado, unAsegurado().construir(), false);

        // Cuando
        DetalleReembolsoResponse r = DetalleReembolsoRestMapper.aResponse(detalle);

        // Entonces
        assertEquals("RE7103", r.pago().referenciaCliente());
        assertEquals("T-1", r.pago().idTransferencia());
        assertNull(r.pago().motivoRechazo());
        assertEquals(new BigDecimal("950000"), r.liquidacion().valorReconocido());
        assertEquals(new BigDecimal("704000"), r.liquidacion().valorAPagar());
        assertEquals("pagado", r.estado());
    }

    @Test
    void dadoReembolsoEnRevision_cuandoSeMapea_entoncesSinLiquidacionNiReferencia() {
        // Dado
        var detalle = new DetalleReembolso(re7107EnRevision().construir(), unAsegurado().construir(), false);

        // Cuando
        DetalleReembolsoResponse r = DetalleReembolsoRestMapper.aResponse(detalle);

        // Entonces
        assertNull(r.liquidacion());
        assertNull(r.pago().referenciaCliente());
        assertNull(r.pago().idTransferencia());
        assertEquals("en_revision", r.estado());
    }
}
