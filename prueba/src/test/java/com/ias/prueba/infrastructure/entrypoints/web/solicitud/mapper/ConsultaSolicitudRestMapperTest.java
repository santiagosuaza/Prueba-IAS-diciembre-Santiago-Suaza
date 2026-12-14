package com.ias.prueba.infrastructure.entrypoints.web.solicitud.mapper;

import static com.ias.prueba.fixtures.DatosPrueba.solicitudAnexoC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ias.prueba.application.usecase.solicitud.SolicitudConsultada;
import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.Contacto;
import com.ias.prueba.domain.model.solicitud.EstadoSolicitud;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out.SolicitudResponse;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** RN-13: el GET enmascara documento y celular; el estado sale como nombre del enum. */
class ConsultaSolicitudRestMapperTest {

    private static final OffsetDateTime RADICADA = OffsetDateTime.of(2026, 12, 11, 10, 0, 0, 0, ZoneOffset.ofHours(-5));

    @Test
    void dadoSolicitudDelAnexoC_cuandoSeMapea_entoncesDocumentoYCelularEnmascarados() {
        // Dado
        SolicitudConsultada consultada = new SolicitudConsultada(solicitudAnexoC("SOL-26-003989"),
                EstadoSolicitud.VENCIDA, RADICADA);

        // Cuando
        SolicitudResponse respuesta = ConsultaSolicitudRestMapper.aResponse(consultada);

        // Entonces
        assertEquals("SOL-26-003989", respuesta.id());
        assertEquals("VENCIDA", respuesta.estado());
        assertEquals("XXXXXX6789", respuesta.asociado().documento());
        assertEquals("XXXXXX2210", respuesta.asociado().celular());
        assertEquals("CC", respuesta.asociado().tipoDocumento());
        assertEquals(Map.of("VIDA_DEUDOR", 7_000L), Map.copyOf(respuesta.seguros()));
        assertEquals(26_065_512L, respuesta.totalAPagar());
        assertEquals(36, respuesta.plazoMeses());
        assertEquals(RADICADA, respuesta.radicada());
    }

    @Test
    void dadoAsociadoSinCelular_cuandoSeMapea_entoncesCelularNull() {
        // Dado
        Solicitud base = solicitudAnexoC("SOL-26-003989");
        Asociado sinCelular = new Asociado(base.asociado().id(), base.asociado().documento(),
                base.asociado().nombres(), new Contacto(null, "natalia@correo.co"), base.asociado().datosLaborales());
        Solicitud solicitud = new Solicitud(base.id(), sinCelular, base.analista(), base.monto(), base.plazoMeses(),
                base.oferta(), base.radicada(), base.vence());

        // Cuando
        SolicitudResponse respuesta = ConsultaSolicitudRestMapper.aResponse(
                new SolicitudConsultada(solicitud, EstadoSolicitud.VIGENTE, RADICADA));

        // Entonces
        assertNull(respuesta.asociado().celular());
        assertEquals("XXXXXX6789", respuesta.asociado().documento());
        assertEquals("VIGENTE", respuesta.estado());
    }
}
