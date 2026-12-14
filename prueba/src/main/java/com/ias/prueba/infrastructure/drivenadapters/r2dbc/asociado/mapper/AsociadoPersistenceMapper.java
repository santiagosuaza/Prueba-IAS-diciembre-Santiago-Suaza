package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.mapper;

import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.AsociadoId;
import com.ias.prueba.domain.model.asociado.Contacto;
import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.asociado.DocumentoIdentidad;
import com.ias.prueba.domain.model.asociado.TipoContrato;
import com.ias.prueba.domain.model.asociado.TipoDocumento;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.AsociadoEntity;

/** Convierte Asociado ↔ AsociadoEntity. Solo copia campos. */
public final class AsociadoPersistenceMapper {

    private AsociadoPersistenceMapper() {
    }

    public static AsociadoEntity aEntidad(Asociado asociado, boolean nuevo) {
        DatosLaborales datos = asociado.datosLaborales();
        return new AsociadoEntity(asociado.id().valor(), asociado.documento().tipo().name(),
                asociado.documento().numero(), asociado.nombres(), asociado.contacto().celular(),
                asociado.contacto().correo(), datos.pagadoraId(), datos.fechaIngreso(), datos.tipoContrato().name(),
                datos.salarioNeto(), datos.descuentosVigentes(), nuevo);
    }

    public static Asociado aDominio(AsociadoEntity entidad) {
        DatosLaborales datos = new DatosLaborales(entidad.pagadoraId(), entidad.fechaIngreso(),
                TipoContrato.valueOf(entidad.tipoContrato()), entidad.salarioNeto(), entidad.descuentosVigentes());
        return new Asociado(new AsociadoId(entidad.id()),
                new DocumentoIdentidad(TipoDocumento.valueOf(entidad.tipoDocumento()), entidad.documento()),
                entidad.nombres(), new Contacto(entidad.celular(), entidad.correo()), datos);
    }
}
