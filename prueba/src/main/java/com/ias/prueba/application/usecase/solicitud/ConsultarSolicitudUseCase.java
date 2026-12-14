package com.ias.prueba.application.usecase.solicitud;

import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.gateways.SolicitudRepositoryPort;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * RF-02: consulta una solicitud. La agencia va dentro de la consulta y el dominio la vuelve a verificar (RN-11,
 * ADR-007): inexistente, de otra agencia o id mal formado dan el mismo NoEncontradoException. El estado se calcula
 * en cada lectura con el reloj de negocio (RN-10, S-07); no hay caché (ADR-008).
 */
@Service
public class ConsultarSolicitudUseCase {

    static final String NO_ENCONTRADA = "Solicitud no encontrada";

    private final SolicitudRepositoryPort solicitudes;
    private final Clock reloj;

    public ConsultarSolicitudUseCase(SolicitudRepositoryPort solicitudes, Clock reloj) {
        this.solicitudes = solicitudes;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public Mono<SolicitudConsultada> ejecutar(String id, Analista analista) {
        return solicitudes.buscarPorIdYAgencia(id, analista.agencia())
                .filter(solicitud -> solicitud.esVisiblePara(analista))
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(NO_ENCONTRADA)))
                .map(this::consultadaHoy);
    }

    private SolicitudConsultada consultadaHoy(Solicitud solicitud) {
        return new SolicitudConsultada(
                solicitud,
                solicitud.estadoAl(LocalDate.now(reloj)),
                solicitud.radicada().atZone(reloj.getZone()).toOffsetDateTime());
    }
}
