package com.ias.prueba.domain.model;

import java.util.Optional;

/** Strategy: cada seguro decide si aplica y cuánto vale. Un seguro nuevo es una clase nueva (Open/Closed). */
public interface ReglaSeguro {

    Optional<Seguro> aplicar(SolicitudCredito solicitud);
}
