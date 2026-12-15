package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso.mapper;

import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.reembolso.Cufe;
import com.ias.prueba.domain.model.reembolso.Decision;
import com.ias.prueba.domain.model.reembolso.Diagnostico;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Pago;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso.ReembolsoEntity;
import java.math.BigDecimal;
import java.util.Optional;

/** Dominio ↔ fila, sin lógica (ADR-002). Liquidación ausente (en revisión) = columnas de valores en NULL. */
public final class ReembolsoPersistenceMapper {

    private ReembolsoPersistenceMapper() {
    }

    public static ReembolsoEntity aEntidad(Reembolso reembolso) {
        SolicitudRadicacion s = reembolso.solicitud();
        Optional<Liquidacion> liquidacion = reembolso.liquidacion();
        Pago pago = reembolso.pago();
        Long id = reembolso.id().orElse(null);
        Long version = reembolso.id().isPresent() ? reembolso.version() : null;
        return new ReembolsoEntity(id, s.codigoAsegurado(), reembolso.idempotencyKey(), s.cufe().valor(),
                s.nitPrestador(), s.cups(), s.cantidad(), s.diagnostico().codigo(), s.fechaServicio(),
                s.fechaFactura(), reembolso.fechaRadicacion(), s.valorPagado(),
                CodigoEnum.codigo(reembolso.decision()), reembolso.motivo(),
                liquidacion.map(Liquidacion::valorReconocido).orElse(null),
                liquidacion.map(Liquidacion::deducibleAplicado).orElse(null),
                liquidacion.map(Liquidacion::coaseguro).orElse(null),
                liquidacion.map(Liquidacion::valorAPagar).orElse(null),
                CodigoEnum.codigo(reembolso.estado()), pago.enviado(), pago.idTransferencia().orElse(null),
                pago.motivoRechazo().orElse(null), version);
    }

    public static Reembolso aDominio(ReembolsoEntity fila) {
        var solicitud = new SolicitudRadicacion(fila.asegurado(), Cufe.de(fila.cufe()), fila.nitPrestador(),
                fila.cups(), fila.cantidad(), new Diagnostico(fila.diagnostico()), fila.fechaServicio(),
                fila.fechaFactura(), fila.valorPagado());
        var pago = new Pago(Boolean.TRUE.equals(fila.pagoEnviado()), Optional.ofNullable(fila.idTransferencia()),
                Optional.ofNullable(fila.motivoPago()));
        return new Reembolso(Optional.of(fila.id()), solicitud, fila.idempotencyKey(), fila.fechaRadicacion(),
                enumDe(Decision.class, fila.decision()), fila.motivo(), liquidacionDe(fila),
                enumDe(EstadoReembolso.class, fila.estado()), pago, fila.version());
    }

    private static Optional<Liquidacion> liquidacionDe(ReembolsoEntity fila) {
        BigDecimal reconocido = fila.valorReconocido();
        return Optional.ofNullable(reconocido).map(valor -> new Liquidacion(valor, fila.deducibleAplicado(),
                fila.coaseguro(), fila.valorAPagar()));
    }

    private static <E extends Enum<E>> E enumDe(Class<E> tipo, String codigo) {
        return CodigoEnum.buscar(tipo, codigo)
                .orElseThrow(() -> new IllegalStateException("Valor desconocido en la BD para " + tipo.getSimpleName()));
    }
}
