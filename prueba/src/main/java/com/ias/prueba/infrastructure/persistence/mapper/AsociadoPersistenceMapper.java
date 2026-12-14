package com.ias.prueba.infrastructure.persistence.mapper;

import com.ias.prueba.domain.model.Asociado;
import com.ias.prueba.domain.model.AsociadoId;
import com.ias.prueba.domain.model.Contacto;
import com.ias.prueba.domain.model.DatosLaborales;
import com.ias.prueba.domain.model.DocumentoIdentidad;
import com.ias.prueba.domain.model.TipoContrato;
import com.ias.prueba.domain.model.TipoDocumento;
import com.ias.prueba.infrastructure.persistence.AsociadoEntity;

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
