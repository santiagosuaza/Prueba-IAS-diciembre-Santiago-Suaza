package com.ias.prueba.domain.model.analista.gateways;

import com.ias.prueba.domain.model.analista.AnalistaAcreditado;
import com.ias.prueba.domain.model.analista.TokenAcceso;

/** Firma el token de acceso de un analista acreditado. Síncrono: firmar es CPU puro y rápido. */
public interface EmisorTokenPort {

    TokenAcceso emitir(AnalistaAcreditado analista);
}
