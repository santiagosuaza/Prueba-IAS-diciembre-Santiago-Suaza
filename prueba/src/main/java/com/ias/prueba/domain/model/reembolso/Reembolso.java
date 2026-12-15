package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Agregado raíz: la solicitud radicada con su decisión, liquidación, estado y pago. Inmutable: el estado solo
 * cambia con métodos de negocio que devuelven una copia. id vacío hasta que la BD lo asigna (AUTO_INCREMENT).
 */
public record Reembolso(Optional<Long> id, SolicitudRadicacion solicitud, String idempotencyKey,
                        LocalDate fechaRadicacion, Decision decision, String motivo,
                        Optional<Liquidacion> liquidacion, EstadoReembolso estado, Pago pago, long version) {

    public static final String MOTIVO_CUBIERTO = "cubierto";
    private static final String PREFIJO_CODIGO = "RE-";
    private static final String PREFIJO_REFERENCIA = "RE";

    public Reembolso {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(fechaRadicacion, "fechaRadicacion");
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(motivo, "motivo");
        Objects.requireNonNull(liquidacion, "liquidacion");
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(pago, "pago");
    }

    /** RN-09 / RN-10: aprobado; pago_en_proceso si hay valor a pagar, si no cerrado_sin_pago. */
    public static Reembolso aprobado(SolicitudRadicacion solicitud, String idempotencyKey, LocalDate fechaRadicacion,
                                     Liquidacion liquidacion) {
        return new Reembolso(Optional.empty(), solicitud, idempotencyKey, fechaRadicacion, Decision.APROBADO,
                MOTIVO_CUBIERTO, Optional.of(liquidacion), liquidacion.estadoAprobado(), Pago.pendiente(), 0L);
    }

    /** RN-02 a RN-05: negado (valores en 0) o en revisión (sin liquidación) según el dictamen de una regla. */
    public static Reembolso dictaminado(SolicitudRadicacion solicitud, String idempotencyKey,
                                        LocalDate fechaRadicacion, Dictamen dictamen) {
        return new Reembolso(Optional.empty(), solicitud, idempotencyKey, fechaRadicacion, dictamen.decision(),
                dictamen.motivo(), dictamen.liquidacion(), dictamen.estado(), Pago.pendiente(), 0L);
    }

    /** Código de la API: "RE-" + id (ADR-016). */
    public String codigo() {
        return PREFIJO_CODIGO + id.orElseThrow(() -> new IllegalStateException("Reembolso sin id"));
    }

    /** RN-15 / ADR-006: referencia determinística ante el banco, "RE" + id (alfanumérica, ≤ 20). */
    public String referenciaCliente() {
        return PREFIJO_REFERENCIA + id.orElseThrow(() -> new IllegalStateException("Reembolso sin id"));
    }

    /** RN-09: hay pago solo si se aprobó con valor a pagar mayor que 0. */
    public boolean requierePago() {
        return liquidacion.map(Liquidacion::requierePago).orElse(false);
    }

    /** RN-11. */
    public boolean perteneceA(String codigoAsegurado) {
        return solicitud.codigoAsegurado().equals(codigoAsegurado);
    }

    /** RN-14: un reenvío con la misma Idempotency-Key debe traer la misma factura. */
    public boolean esMismaFactura(Cufe cufe) {
        return solicitud.cufe().equals(cufe);
    }

    /** RN-14: el reenvío devuelve este mismo reembolso; si la clave llega con otra factura, es un conflicto. */
    public Reembolso confirmarReenvio(Cufe cufe) {
        if (!esMismaFactura(cufe)) {
            throw new ConflictoException("IDEMPOTENCY_KEY_REUTILIZADA",
                    "La Idempotency-Key ya se usó con otra factura");
        }
        return this;
    }

    /**
     * RN-13: solo un reembolso en_revision se puede resolver (si no, 409). Devuelve la copia resuelta y, si se
     * aprobó, el asegurado con el deducible actualizado; el asegurado debe venir bloqueado (FOR UPDATE).
     */
    public RevisionResuelta resolverRevision(ResolucionRevision resolucion, Asegurado asegurado) {
        if (estado != EstadoReembolso.EN_REVISION) {
            throw new ConflictoException("REEMBOLSO_NO_EN_REVISION", "El reembolso no está en revisión");
        }
        return resolucion.aplicarA(this, asegurado);
    }

    @Override
    public String toString() {
        return "Reembolso[" + id.map(Object::toString).orElse("nuevo") + ", " + decision + ", " + estado + "]";
    }
}
