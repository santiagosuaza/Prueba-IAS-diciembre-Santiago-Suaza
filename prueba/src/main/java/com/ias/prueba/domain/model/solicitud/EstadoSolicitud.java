package com.ias.prueba.domain.model.solicitud;

/** Estado de la preaprobación. No se guarda: se calcula en cada consulta (RN-10, S-07). */
public enum EstadoSolicitud {
    VIGENTE,
    VENCIDA
}
