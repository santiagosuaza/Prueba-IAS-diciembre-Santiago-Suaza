package com.ias.prueba.domain.model.solicitud;

import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.libranza.Oferta;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/** Raíz del agregado: la solicitud radicada con la foto de su oferta (S-14). Inmutable. */
public record Solicitud(SolicitudId id, Asociado asociado, Analista analista, long monto, int plazoMeses,
                        Oferta oferta, Instant radicada, LocalDate vence) {

    public Solicitud {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(asociado, "asociado");
        Objects.requireNonNull(analista, "analista");
        Objects.requireNonNull(oferta, "oferta");
        Objects.requireNonNull(radicada, "radicada");
        Objects.requireNonNull(vence, "vence");
    }

    /** RN-10: vence = fecha de radicación en la zona de negocio + días de vigencia. */
    public static Solicitud radicar(SolicitudId id, Asociado asociado, Analista analista, long monto, int plazoMeses,
                                    Oferta oferta, Instant ahora, ZoneId zona, int vigenciaDias) {
        Objects.requireNonNull(ahora, "ahora");
        Objects.requireNonNull(zona, "zona");
        LocalDate vence = LocalDate.ofInstant(ahora, zona).plusDays(vigenciaDias);
        return new Solicitud(id, asociado, analista, monto, plazoMeses, oferta, ahora, vence);
    }

    /** RN-10 y S-07: el día del vencimiento sigue VIGENTE; después, VENCIDA. */
    public EstadoSolicitud estadoAl(LocalDate hoy) {
        Objects.requireNonNull(hoy, "hoy");
        return hoy.isAfter(vence) ? EstadoSolicitud.VENCIDA : EstadoSolicitud.VIGENTE;
    }

    /** RN-11: solo la ve un analista de la misma agencia. */
    public boolean esVisiblePara(Analista consultante) {
        Objects.requireNonNull(consultante, "consultante");
        return analista.agencia().equals(consultante.agencia());
    }
}
