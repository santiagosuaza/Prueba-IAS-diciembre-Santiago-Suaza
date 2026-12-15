package com.ias.prueba.carga;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Acumula latencias y códigos de una corrida de {@link MedicionRadicacion} e imprime los percentiles. */
final class Resultado {

    private final List<Long> latenciasMs = new ArrayList<>();
    private final Map<String, Integer> porEstado = new TreeMap<>();
    private String primeraUbicacion;
    private long duracionMs;

    synchronized void registrar(long ms, HttpResponse<String> respuesta) {
        latenciasMs.add(ms);
        String estado = respuesta == null ? "ERROR_CONEXION" : String.valueOf(respuesta.statusCode());
        porEstado.merge(estado, 1, Integer::sum);
        if (primeraUbicacion == null && respuesta != null) {
            primeraUbicacion = respuesta.headers().firstValue("Location").orElse(null);
        }
    }

    synchronized void duracionMs(long duracionMs) {
        this.duracionMs = duracionMs;
    }

    synchronized String primeraUbicacion() {
        if (primeraUbicacion == null) {
            throw new IllegalStateException("Ningún POST devolvió Location: no hay id para medir el GET");
        }
        return primeraUbicacion;
    }

    /** Imprime el resumen y devuelve si cumple: p95 bajo el umbral y todas las respuestas con el código esperado. */
    synchronized boolean imprimir(int codigoEsperado, long umbralMs) {
        List<Long> ordenadas = new ArrayList<>(latenciasMs);
        ordenadas.sort(null);
        int correctas = porEstado.getOrDefault(String.valueOf(codigoEsperado), 0);
        long p95 = percentil(ordenadas, 95);
        System.out.printf("duración    %.1f s · tasa real %.2f/s%n",
                duracionMs / 1000.0, ordenadas.size() * 1000.0 / Math.max(1, duracionMs));
        System.out.printf("respuestas  %s · errores %d de %d%n", porEstado, ordenadas.size() - correctas,
                ordenadas.size());
        System.out.printf("latencia    p50 %d ms · p95 %d ms · p99 %d ms · máx %d ms%n",
                percentil(ordenadas, 50), p95, percentil(ordenadas, 99), percentil(ordenadas, 100));
        boolean cumple = p95 < umbralMs && correctas == ordenadas.size();
        System.out.printf("resultado   %s (p95 < %d ms y 100 %% %d)%n", cumple ? "CUMPLE" : "NO CUMPLE",
                umbralMs, codigoEsperado);
        return cumple;
    }

    private static long percentil(List<Long> ordenadas, int p) {
        if (ordenadas.isEmpty()) {
            return 0;
        }
        int indice = (int) Math.ceil(p / 100.0 * ordenadas.size()) - 1;
        return ordenadas.get(Math.min(ordenadas.size() - 1, Math.max(0, indice)));
    }
}
