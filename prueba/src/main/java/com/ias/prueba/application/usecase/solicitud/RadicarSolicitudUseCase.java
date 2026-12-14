package com.ias.prueba.application.usecase.solicitud;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.AsociadoId;
import com.ias.prueba.domain.model.asociado.gateways.AsociadoRepositoryPort;
import com.ias.prueba.domain.model.libranza.CodigoRechazo;
import com.ias.prueba.domain.model.libranza.Oferta;
import com.ias.prueba.domain.model.libranza.ParametrosLibranza;
import com.ias.prueba.domain.model.libranza.SimuladorLibranza;
import com.ias.prueba.domain.model.pagadora.Pagadora;
import com.ias.prueba.domain.model.pagadora.gateways.PagadoraCatalogoPort;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.SolicitudId;
import com.ias.prueba.domain.model.solicitud.gateways.ConsecutivoPort;
import com.ias.prueba.domain.model.solicitud.gateways.SolicitudRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * RF-01: radica una solicitud. Primero calcula la oferta (sin escribir nada: si una regla la rechaza, no se guarda
 * nada ni se consume un consecutivo); después registra o actualiza el asociado (RN-12), toma el consecutivo
 * (RN-14) y guarda la solicitud con la foto de la oferta. Todo en una transacción.
 */
@Service
public class RadicarSolicitudUseCase {

    private static final Logger log = LoggerFactory.getLogger(RadicarSolicitudUseCase.class);

    private final PagadoraCatalogoPort pagadoras;
    private final AsociadoRepositoryPort asociados;
    private final SolicitudRepositoryPort solicitudes;
    private final ConsecutivoPort consecutivos;
    private final SimuladorLibranza simulador;
    private final ParametrosLibranza parametros;
    private final Clock reloj;

    public RadicarSolicitudUseCase(PagadoraCatalogoPort pagadoras, AsociadoRepositoryPort asociados,
                                   SolicitudRepositoryPort solicitudes, ConsecutivoPort consecutivos,
                                   SimuladorLibranza simulador, ParametrosLibranza parametros, Clock reloj) {
        this.pagadoras = pagadoras;
        this.asociados = asociados;
        this.solicitudes = solicitudes;
        this.consecutivos = consecutivos;
        this.simulador = simulador;
        this.parametros = parametros;
        this.reloj = reloj;
    }

    @Transactional
    public Mono<Solicitud> ejecutar(RadicarSolicitudComando comando, Analista analista) {
        return calcularOferta(comando)
                .flatMap(oferta -> registrarOActualizar(comando)
                        .flatMap(asociado -> radicar(comando, analista, asociado, oferta)))
                .doOnNext(solicitud -> log.info("Solicitud radicada id={} agencia={} analista={}",
                        solicitud.id().valor(), analista.agencia(), analista.usuario()));
    }

    /** RN-01 a RN-09 y RN-16: cálculo puro; una pagadora que no está en el catálogo no tiene convenio. */
    private Mono<Oferta> calcularOferta(RadicarSolicitudComando comando) {
        String pagadoraId = comando.datosLaborales().pagadoraId();
        return pagadoras.buscar(pagadoraId)
                .switchIfEmpty(Mono.error(() -> pagadoraInexistente(pagadoraId)))
                .map(pagadora -> simular(comando, pagadora));
    }

    private Oferta simular(RadicarSolicitudComando comando, Pagadora pagadora) {
        return simulador.simular(comando.solicitudCredito(LocalDate.now(reloj)), pagadora);
    }

    /** RN-12: si el documento ya existe se actualiza; si no, se registra con un id ASO nuevo. */
    private Mono<Asociado> registrarOActualizar(RadicarSolicitudComando comando) {
        return asociados.buscarPorDocumento(comando.documento())
                .map(comando::actualizar)
                .flatMap(asociados::actualizar)
                .switchIfEmpty(Mono.defer(() -> registrarNuevo(comando)));
    }

    private Mono<Asociado> registrarNuevo(RadicarSolicitudComando comando) {
        return consecutivos.siguienteAsociado()
                .map(numero -> comando.nuevoAsociado(AsociadoId.de(numero)))
                .flatMap(asociados::registrar);
    }

    /** RN-10 y RN-14: id SOL con el año de radicación en Bogotá y vencimiento a los días de vigencia. */
    private Mono<Solicitud> radicar(RadicarSolicitudComando comando, Analista analista, Asociado asociado,
                                    Oferta oferta) {
        Instant ahora = reloj.instant();
        LocalDate fecha = LocalDate.ofInstant(ahora, parametros.zona());
        return consecutivos.siguienteSolicitud()
                .map(numero -> Solicitud.radicar(SolicitudId.de(fecha, numero), asociado, analista,
                        comando.monto(), comando.plazoMeses(), oferta, ahora, parametros.zona(),
                        parametros.vigenciaDias()))
                .flatMap(solicitudes::guardar);
    }

    private static ReglaNegocioException pagadoraInexistente(String pagadoraId) {
        return new ReglaNegocioException(CodigoRechazo.PAGADORA_SIN_CONVENIO,
                "La pagadora " + pagadoraId + " no tiene convenio vigente");
    }
}
