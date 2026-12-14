package com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud.mapper;

import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.libranza.Advertencia;
import com.ias.prueba.domain.model.libranza.Oferta;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.Seguro;
import com.ias.prueba.domain.model.seguro.TipoSeguro;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.SolicitudId;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.AsociadoEntity;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.mapper.AsociadoPersistenceMapper;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud.SolicitudEntity;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Convierte Solicitud ↔ SolicitudEntity. Solo copia y convierte formatos: advertencias en CSV, el seguro de vida
 * en su columna y radicada Instant ↔ LocalDateTime en UTC. La oferta se reconstruye con las columnas guardadas.
 */
public final class SolicitudPersistenceMapper {

    private static final String SEPARADOR = ",";

    private SolicitudPersistenceMapper() {
    }

    public static SolicitudEntity aEntidad(Solicitud solicitud) {
        Oferta oferta = solicitud.oferta();
        return new SolicitudEntity(solicitud.id().valor(), solicitud.asociado().id().valor(),
                solicitud.analista().agencia(), solicitud.analista().usuario(),
                solicitud.asociado().datosLaborales().pagadoraId(), solicitud.monto(), solicitud.plazoMeses(),
                oferta.segmento().name(), oferta.tasaMensual(), oferta.cuotaCapitalInteres(),
                valorSeguroVida(oferta.seguros()), oferta.cuotaTotal(), oferta.totalAPagar(), oferta.compromiso(),
                aCsv(oferta.advertencias()), LocalDateTime.ofInstant(solicitud.radicada(), ZoneOffset.UTC),
                solicitud.vence());
    }

    public static Solicitud aDominio(SolicitudEntity entidad, AsociadoEntity asociado) {
        return new Solicitud(new SolicitudId(entidad.id()), AsociadoPersistenceMapper.aDominio(asociado),
                new Analista(entidad.analista(), entidad.agencia()), entidad.monto(), entidad.plazoMeses(),
                aOferta(entidad), entidad.radicada().toInstant(ZoneOffset.UTC), entidad.vence());
    }

    private static Oferta aOferta(SolicitudEntity entidad) {
        List<Seguro> seguros = List.of(new Seguro(TipoSeguro.VIDA_DEUDOR, entidad.seguroVidaDeudor()));
        return new Oferta(Segmento.valueOf(entidad.segmentoAplicado()), entidad.tasaMensual(),
                entidad.cuotaCapitalInteres(), seguros, entidad.cuotaTotal(), entidad.totalAPagar(),
                entidad.compromiso(), deCsv(entidad.advertencias()));
    }

    private static long valorSeguroVida(List<Seguro> seguros) {
        return seguros.stream()
                .filter(seguro -> seguro.tipo() == TipoSeguro.VIDA_DEUDOR)
                .mapToLong(Seguro::valor)
                .sum();
    }

    private static String aCsv(List<Advertencia> advertencias) {
        return advertencias.stream().map(Advertencia::name).collect(Collectors.joining(SEPARADOR));
    }

    private static List<Advertencia> deCsv(String csv) {
        return Arrays.stream(csv.split(SEPARADOR))
                .filter(valor -> !valor.isBlank())
                .map(Advertencia::valueOf)
                .toList();
    }
}
