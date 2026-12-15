package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Código único de la factura electrónica, normalizado a minúsculas (RN-01, ADR-008): dos CUFE que solo difieren
 * en mayúsculas son iguales. Se aceptan de 16 a 96 hexadecimales (S-01).
 */
public record Cufe(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^[0-9a-fA-F]{16,96}$");
    private static final int VISIBLES = 8;

    public Cufe {
        Objects.requireNonNull(valor, "valor");
        if (!FORMATO.matcher(valor).matches()) {
            throw new ReglaNegocioException("CUFE_INVALIDO", "El CUFE debe tener de 16 a 96 caracteres hexadecimales");
        }
        valor = valor.toLowerCase(Locale.ROOT);
    }

    public static Cufe de(String valor) {
        return new Cufe(valor);
    }

    @Override
    public String toString() {
        return valor.substring(0, VISIBLES) + "...";
    }
}
