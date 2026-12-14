package com.ias.prueba.domain.model.asociado;

import java.util.Objects;

/** Identidad del asociado: (tipo, número) es único (S-10). */
public record DocumentoIdentidad(TipoDocumento tipo, String numero) {

    public DocumentoIdentidad {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(numero, "numero");
        if (numero.isBlank()) {
            throw new IllegalArgumentException("El número de documento no puede estar vacío");
        }
    }

    /** RN-13: "1020456789" → "XXXXXX6789". */
    public String enmascarado() {
        return Enmascarador.enmascarar(numero);
    }

    /** R9: nunca imprime el número completo. */
    @Override
    public String toString() {
        return "DocumentoIdentidad[tipo=" + tipo + ", numero=" + enmascarado() + "]";
    }
}
