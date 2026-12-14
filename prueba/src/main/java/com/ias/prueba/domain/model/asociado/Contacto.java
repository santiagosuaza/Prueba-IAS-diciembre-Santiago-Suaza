package com.ias.prueba.domain.model.asociado;

import java.util.Optional;

/** Contacto del asociado. Ambos anulables: la semilla del Anexo B no los trae (S-11). */
public record Contacto(String celular, String correo) {

    /** Contacto sin datos, para los asociados de la semilla. */
    public static Contacto vacio() {
        return new Contacto(null, null);
    }

    /** RN-13: "3157782210" → "XXXXXX2210"; vacío si no hay celular. */
    public Optional<String> celularEnmascarado() {
        return Optional.ofNullable(celular).map(Enmascarador::enmascarar);
    }

    /** R9: nunca imprime el celular ni el correo completos. */
    @Override
    public String toString() {
        return "Contacto[celular=" + celularEnmascarado().orElse("") + ", correo=***]";
    }
}
