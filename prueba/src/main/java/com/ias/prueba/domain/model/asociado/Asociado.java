package com.ias.prueba.domain.model.asociado;

import java.util.Objects;

/** Asociado del fondo. Inmutable: los cambios devuelven una copia (RN-12). */
public record Asociado(AsociadoId id, DocumentoIdentidad documento, String nombres, Contacto contacto,
                       DatosLaborales datosLaborales) {

    public Asociado {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(documento, "documento");
        Objects.requireNonNull(nombres, "nombres");
        Objects.requireNonNull(datosLaborales, "datosLaborales");
        contacto = contacto == null ? Contacto.vacio() : contacto;
    }

    /** RN-12 y S-10: se actualizan los datos laborales y el contacto; id, documento y nombres se conservan. */
    public Asociado actualizarCon(DatosLaborales nuevosDatos, Contacto nuevoContacto) {
        return new Asociado(id, documento, nombres, nuevoContacto, Objects.requireNonNull(nuevosDatos, "nuevosDatos"));
    }
}
