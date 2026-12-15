package com.ias.prueba.application.usecase.reembolso;

import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.ResolucionRevision;
import com.ias.prueba.domain.model.reembolso.RevisionResuelta;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.domain.model.usuario.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * RF-03: el auditor resuelve un reembolso en revisión (RN-13). Bloquea al asegurado (FOR UPDATE, ADR-009) porque
 * aprobar consume deducible; dos auditores sobre el mismo reembolso chocan por @Version (409).
 */
@Service
public class ResolverRevisionUseCase {

    private static final Logger log = LoggerFactory.getLogger(ResolverRevisionUseCase.class);

    private final ReembolsoRepository reembolsos;
    private final AseguradoRepository asegurados;

    public ResolverRevisionUseCase(ReembolsoRepository reembolsos, AseguradoRepository asegurados) {
        this.reembolsos = reembolsos;
        this.asegurados = asegurados;
    }

    @Transactional
    public Mono<Reembolso> ejecutar(Usuario usuario, long id, ResolucionRevision resolucion) {
        return Mono.fromRunnable(usuario::exigirAuditor)
                .then(Mono.defer(() -> reembolsos.buscarPorId(id)))
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "REEMBOLSO_NO_ENCONTRADO", "El reembolso no existe")))
                .flatMap(reembolso -> resolver(reembolso, resolucion))
                .flatMap(this::guardar)
                .doOnNext(guardado -> log.info("Revisión resuelta reembolso={} decision={} estado={}",
                        guardado.codigo(), guardado.decision(), guardado.estado()));
    }

    private Mono<RevisionResuelta> resolver(Reembolso reembolso, ResolucionRevision resolucion) {
        return asegurados.buscarParaActualizar(reembolso.solicitud().codigoAsegurado())
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "ASEGURADO_NO_ENCONTRADO", "El asegurado no existe")))
                .map(asegurado -> reembolso.resolverRevision(resolucion, asegurado));
    }

    private Mono<Reembolso> guardar(RevisionResuelta resuelta) {
        return Mono.justOrEmpty(resuelta.aseguradoActualizado())
                .flatMap(asegurados::actualizarDeducible)
                .then(Mono.defer(() -> reembolsos.guardar(resuelta.reembolso())));
    }
}
