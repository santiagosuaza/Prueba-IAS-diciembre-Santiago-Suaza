package com.ias.prueba.domain.model.libranza;

import com.ias.prueba.domain.model.pagadora.Pagadora;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.ReglaSeguro;
import com.ias.prueba.domain.model.seguro.Seguro;
import com.ias.prueba.domain.model.solicitud.SolicitudCredito;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Servicio de dominio puro que calcula la oferta. Orden de evaluación RN-16: rangos (RN-02), convenio (RN-01),
 * segmento (RN-03, RN-04) y capacidad (RN-08). Los seguros llegan como Strategy (ReglaSeguro).
 */
public final class SimuladorLibranza {

    private final ParametrosLibranza parametros;
    private final List<ReglaSeguro> reglasSeguro;

    public SimuladorLibranza(ParametrosLibranza parametros, List<ReglaSeguro> reglasSeguro) {
        this.parametros = Objects.requireNonNull(parametros, "parametros");
        this.reglasSeguro = List.copyOf(Objects.requireNonNull(reglasSeguro, "reglasSeguro"));
    }

    public Oferta simular(SolicitudCredito solicitud, Pagadora pagadora) {
        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(pagadora, "pagadora");
        parametros.validarMontoYPlazo(solicitud.monto(), solicitud.plazo());
        pagadora.exigirConvenioVigente();
        Segmento segmento = segmentoAplicado(solicitud, pagadora);
        BigDecimal tasa = parametros.tasaPara(segmento);
        long cuota = CuotaFrancesa.calcular(solicitud.monto(), tasa, solicitud.plazo());
        List<Seguro> seguros = calcularSeguros(solicitud);
        long cuotaTotal = Oferta.calcularCuotaTotal(cuota, seguros);
        Compromiso compromiso = solicitud.datos().compromisoCon(cuotaTotal);
        compromiso.exigirNoSuperar(parametros.limiteLegal());
        return new Oferta(segmento, tasa, cuota, seguros, cuotaTotal,
                Oferta.calcularTotalAPagar(cuotaTotal, solicitud.plazo()),
                compromiso.valor(), advertencias(compromiso));
    }

    private Segmento segmentoAplicado(SolicitudCredito solicitud, Pagadora pagadora) {
        long meses = solicitud.datos().mesesCompletosAl(solicitud.fecha());
        return pagadora.segmentoAplicable(meses, parametros.antiguedadMinimaMeses());
    }

    private List<Seguro> calcularSeguros(SolicitudCredito solicitud) {
        return reglasSeguro.stream()
                .map(regla -> regla.aplicar(solicitud))
                .flatMap(Optional::stream)
                .toList();
    }

    private List<Advertencia> advertencias(Compromiso compromiso) {
        return compromiso.supera(parametros.umbralAlerta()) ? List.of(Advertencia.COMPROMISO_ALTO) : List.of();
    }
}
