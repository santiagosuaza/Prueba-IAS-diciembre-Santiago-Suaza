package com.ias.prueba.domain.model.usuario;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.NoAutenticadoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.reembolso.Reembolso;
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

    /** GET /reembolsos/{reembolso}: auditor y operaciones ven todos; un asegurado solo los suyos (ajeno → 404, S-09). */
    public void exigirPuedeConsultar(Reembolso reembolso) {
        if (rol == Rol.ASEGURADO && !reembolso.perteneceA(codigo)) {
            throw new NoEncontradoException("REEMBOLSO_NO_ENCONTRADO", "El reembolso no existe");
        }
    }

    /** RN-12: el diagnóstico solo lo ven el auditor y el asegurado dueño. */
    public boolean puedeVerDiagnostico(Reembolso reembolso) {
        return rol == Rol.AUDITOR || (rol == Rol.ASEGURADO && reembolso.perteneceA(codigo));
    }
}
