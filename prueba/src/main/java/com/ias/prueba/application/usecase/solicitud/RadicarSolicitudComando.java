package com.ias.prueba.application.usecase.solicitud;

import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.AsociadoId;
import com.ias.prueba.domain.model.asociado.Contacto;
import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.asociado.DocumentoIdentidad;
import com.ias.prueba.domain.model.solicitud.SolicitudCredito;
import java.time.LocalDate;
import java.util.Objects;

/** Datos de entrada del caso de uso Radicar: el asociado tal como lo diligenció el analista, el monto y el plazo. */
public record RadicarSolicitudComando(DocumentoIdentidad documento, String nombres, Contacto contacto,
                                      DatosLaborales datosLaborales, long monto, int plazoMeses) {

    public RadicarSolicitudComando {
        Objects.requireNonNull(documento, "documento");
        Objects.requireNonNull(nombres, "nombres");
        Objects.requireNonNull(datosLaborales, "datosLaborales");
    }

    /** Entrada del simulador con la fecha de negocio (Bogotá). */
    public SolicitudCredito solicitudCredito(LocalDate fecha) {
        return new SolicitudCredito(datosLaborales, monto, plazoMeses, fecha);
    }

    /** Asociado nuevo con el id ya asignado por el consecutivo. */
    public Asociado nuevoAsociado(AsociadoId id) {
        return new Asociado(id, documento, nombres, contacto, datosLaborales);
    }

    /** RN-12: el asociado existente queda con los datos laborales y el contacto diligenciados hoy. */
    public Asociado actualizar(Asociado existente) {
        return existente.actualizarCon(datosLaborales, contacto);
    }
}
