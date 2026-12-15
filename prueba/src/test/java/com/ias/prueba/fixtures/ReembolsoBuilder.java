package com.ias.prueba.fixtures;

import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;

import com.ias.prueba.domain.model.reembolso.Decision;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Pago;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/** Reembolso válido por defecto: RE-7103 de 4.1 (R-201, aprobado, 950.000 / 70.000 / 176.000 / 704.000). */
public final class ReembolsoBuilder {

    private Optional<Long> id = Optional.of(7103L);
    private SolicitudRadicacion solicitud = unaSolicitud().construir();
    private String idempotencyKey = "clave-7103";
    private LocalDate fechaRadicacion = LocalDate.of(2026, 11, 5);
    private Decision decision = Decision.APROBADO;
    private String motivo = Reembolso.MOTIVO_CUBIERTO;
    private Optional<Liquidacion> liquidacion = Optional.of(liquidacion(950000, 70000, 176000, 704000));
    private EstadoReembolso estado = EstadoReembolso.PAGO_EN_PROCESO;
    private long version = 0L;
    private Pago pago = Pago.pendiente();

    private ReembolsoBuilder() {
    }

    public static ReembolsoBuilder unReembolso() {
        return new ReembolsoBuilder();
    }

    /** RE-7107 de 4.1: R-206, CUPS 871121 sin tarifa, en revisión y sin liquidación. */
    public static ReembolsoBuilder re7107EnRevision() {
        return unReembolso().conId(7107L)
                .conSolicitud(unaSolicitud().conAsegurado("R-206").conCufe("c63b2e94f7a0185d").conCups("871121")
                        .conFechaServicio("2026-11-08").conFechaFactura("2026-11-08").conValorPagado(180000)
                        .construir())
                .enRevision();
    }

    public ReembolsoBuilder conId(Long id) {
        this.id = Optional.ofNullable(id);
        return this;
    }

    public ReembolsoBuilder sinId() {
        return conId(null);
    }

    public ReembolsoBuilder conSolicitud(SolicitudRadicacion solicitud) {
        this.solicitud = solicitud;
        return this;
    }

    public ReembolsoBuilder conLiquidacion(long reconocido, long deducible, long coaseguro, long aPagar) {
        this.liquidacion = Optional.of(liquidacion(reconocido, deducible, coaseguro, aPagar));
        this.estado = this.liquidacion.get().estadoAprobado();
        return this;
    }

    public ReembolsoBuilder enRevision() {
        this.decision = Decision.EN_REVISION;
        this.motivo = "cups_sin_tarifa";
        this.liquidacion = Optional.empty();
        this.estado = EstadoReembolso.EN_REVISION;
        return this;
    }

    public ReembolsoBuilder conEstado(EstadoReembolso estado) {
        this.estado = estado;
        return this;
    }

    /** Pago ya enviado al banco (RN-15), con o sin id de transferencia. */
    public ReembolsoBuilder enviado(String idTransferencia) {
        this.pago = Pago.enviado(Optional.ofNullable(idTransferencia));
        return this;
    }

    public ReembolsoBuilder conVersion(long version) {
        this.version = version;
        return this;
    }

    public Reembolso construir() {
        return new Reembolso(id, solicitud, idempotencyKey, fechaRadicacion, decision, motivo, liquidacion, estado,
                pago, version);
    }

    /** Copia del reembolso con el id que asignaría la BD al insertar. */
    public static Reembolso conIdAsignado(Reembolso r, long id) {
        return new Reembolso(Optional.of(id), r.solicitud(), r.idempotencyKey(), r.fechaRadicacion(), r.decision(),
                r.motivo(), r.liquidacion(), r.estado(), r.pago(), r.version());
    }

    private static Liquidacion liquidacion(long reconocido, long deducible, long coaseguro, long aPagar) {
        return new Liquidacion(BigDecimal.valueOf(reconocido), BigDecimal.valueOf(deducible),
                BigDecimal.valueOf(coaseguro), BigDecimal.valueOf(aPagar));
    }
}
