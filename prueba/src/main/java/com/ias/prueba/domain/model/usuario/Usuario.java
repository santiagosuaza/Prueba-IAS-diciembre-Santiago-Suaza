package com.ias.prueba.domain.model.usuario;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.NoAutenticadoException;
import com.ias.prueba.domain.model.comun.CodigoEnum;
import java.util.Objects;
import java.util.regex.Pattern;

/** Identidad de quien llama y sus reglas de acceso (RN-11). */
public record Usuario(Rol rol, String codigo) {

    private static final Pattern FORMATO = Pattern.compile("^([a-z]{1,20}):([A-Za-z0-9-]{1,20})$");

    public Usuario {
        Objects.requireNonNull(rol, "rol");
        Objects.requireNonNull(codigo, "codigo");
    }

    /** "asegurado:R-201" → Usuario(ASEGURADO, "R-201"). Nulo, mal formado o rol desconocido → 401. */
    public static Usuario desdeEncabezado(String encabezado) {
        var partes = FORMATO.matcher(encabezado == null ? "" : encabezado.trim());
        if (!partes.matches()) {
            throw new NoAutenticadoException();
        }
        Rol rol = CodigoEnum.buscar(Rol.class, partes.group(1)).orElseThrow(NoAutenticadoException::new);
        return new Usuario(rol, partes.group(2));
    }

    /** POST /reembolsos: solo el rol asegurado y para sí mismo. */
    public void exigirAseguradoPropio(String codigoAsegurado) {
        if (rol != Rol.ASEGURADO || !codigo.equals(codigoAsegurado)) {
            throw new AccesoDenegadoException();
        }
    }

    /** POST /reembolsos/{reembolso}/revision: solo auditores médicos. */
    public void exigirAuditor() {
        if (rol != Rol.AUDITOR) {
            throw new AccesoDenegadoException();
        }
    }
}
