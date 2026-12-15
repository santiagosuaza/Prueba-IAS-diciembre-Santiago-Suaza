package com.ias.prueba.application.usecase.reembolso;

import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.domain.model.usuario.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/** RF-02: consulta un reembolso por id, con el control de acceso (RN-11) y la visibilidad del diagnóstico (RN-12). */
@Service
public class ConsultarReembolsoUseCase {

    private final ReembolsoRepository reembolsos;
    private final AseguradoRepository asegurados;

    public ConsultarReembolsoUseCase(ReembolsoRepository reembolsos, AseguradoRepository asegurados) {
        this.reembolsos = reembolsos;
        this.asegurados = asegurados;
    }

    @Transactional(readOnly = true)
    public Mono<DetalleReembolso> ejecutar(Usuario usuario, long id) {
        return reembolsos.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "REEMBOLSO_NO_ENCONTRADO", "El reembolso no existe")))
                .doOnNext(usuario::exigirPuedeConsultar)
                .flatMap(reembolso -> conAsegurado(usuario, reembolso));
    }

    private Mono<DetalleReembolso> conAsegurado(Usuario usuario, Reembolso reembolso) {
        return asegurados.buscar(reembolso.solicitud().codigoAsegurado())
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "ASEGURADO_NO_ENCONTRADO", "El asegurado no existe")))
                .map(asegurado -> new DetalleReembolso(reembolso, asegurado, usuario.puedeVerDiagnostico(reembolso)));
    }
}
