package com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper;

import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.reembolso.Cufe;
import com.ias.prueba.domain.model.reembolso.DecisionRevision;
import com.ias.prueba.domain.model.reembolso.Diagnostico;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.ResolucionRevision;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.RadicarReembolsoRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.ResolverRevisionRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.ReembolsoResponse;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Request → dominio y dominio → Response, sin lógica de negocio (ADR-002). */
public final class ReembolsoRestMapper {

    private static final Pattern CODIGO = Pattern.compile("^RE-(\\d{1,18})$");

    private ReembolsoRestMapper() {
    }

    public static SolicitudRadicacion aSolicitud(RadicarReembolsoRequest request) {
        return new SolicitudRadicacion(request.asegurado(), Cufe.de(request.cufe()), request.nitPrestador(),
                request.cups(), request.cantidad(), new Diagnostico(request.diagnostico()), request.fechaServicio(),
                request.fechaFactura(), request.valorPagado());
    }

    public static ReembolsoResponse aResponse(Reembolso reembolso) {
        Optional<Liquidacion> liquidacion = reembolso.liquidacion();
        return new ReembolsoResponse(reembolso.codigo(), CodigoEnum.codigo(reembolso.decision()),
                reembolso.motivo(),
                liquidacion.map(Liquidacion::valorReconocido).orElse(null),
                liquidacion.map(Liquidacion::deducibleAplicado).orElse(null),
                liquidacion.map(Liquidacion::coaseguro).orElse(null),
                liquidacion.map(Liquidacion::valorAPagar).orElse(null),
                CodigoEnum.codigo(reembolso.estado()));
    }

    /** "RE-7102" → 7102 (ADR-016). Un código mal formado responde 404, igual que uno inexistente. */
    public static long aId(String codigo) {
        Matcher partes = CODIGO.matcher(codigo);
        if (!partes.matches()) {
            throw new NoEncontradoException("REEMBOLSO_NO_ENCONTRADO", "El reembolso no existe");
        }
        return Long.parseLong(partes.group(1));
    }

    /** decision validada por el DTO ("aprobar" | "negar"); valor_reconocido opcional: el dominio lo exige al aprobar. */
    public static ResolucionRevision aResolucion(ResolverRevisionRequest request) {
        DecisionRevision decision = CodigoEnum.buscar(DecisionRevision.class, request.decision())
                .orElseThrow(() -> new IllegalArgumentException("Decisión de revisión no validada"));
        return new ResolucionRevision(decision, Optional.ofNullable(request.valorReconocido()), request.motivo());
    }
}
