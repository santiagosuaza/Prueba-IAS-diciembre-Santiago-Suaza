package com.ias.prueba.carga;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

/**
 * Medición de carga de T-09 (RF-13, RNF-01, RNF-02). Es una clase main, no un test: no corre con {@code test}.
 * Uso, con la app arriba: {@code .\gradlew.bat medirRadicacion --args="http://localhost:8090"}.
 *
 * <p>Modelo de llegada abierto: cada 1000/RPS ms se lanza una petición sin esperar a la anterior, así una respuesta
 * lenta no frena el ritmo. El tiempo medido incluye leer el cuerpo completo.
 */
public final class MedicionRadicacion {

    private static final String[] ASEGURADOS = {"R-201", "R-202", "R-203", "R-204", "R-205", "R-206"};
    private static final int POST_RPS = 6;
    private static final int POST_SEGUNDOS = 60;
    private static final int GET_RPS = 20;
    private static final int GET_SEGUNDOS = 30;
    private static final long UMBRAL_POST_MS = 3000;
    private static final long UMBRAL_GET_MS = 300;

    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String urlBase;

    private MedicionRadicacion(String urlBase) {
        this.urlBase = urlBase;
    }

    public static void main(String[] args) {
        String urlBase = args.length > 0 ? args[0] : "http://localhost:8080";
        MedicionRadicacion medicion = new MedicionRadicacion(urlBase);
        System.out.println("fecha " + OffsetDateTime.now() + " · app " + urlBase);
        Resultado post = medicion.medir("POST /reembolsos", POST_RPS, POST_SEGUNDOS, medicion::radicacion);
        boolean postCumple = post.imprimir(201, UMBRAL_POST_MS);
        String ruta = post.primeraUbicacion();
        Resultado get = medicion.medir("GET " + ruta, GET_RPS, GET_SEGUNDOS, i -> medicion.consulta(ruta));
        boolean getCumple = get.imprimir(200, UMBRAL_GET_MS);
        System.out.println("RESULTADO GLOBAL " + (postCumple && getCumple ? "CUMPLE" : "NO CUMPLE"));
        System.exit(postCumple && getCumple ? 0 : 1);
    }

    private Resultado medir(String nombre, int rps, int segundos, IntFunction<HttpRequest> peticiones) {
        int total = rps * segundos;
        System.out.printf("%n%s · %d/s durante %d s (%d peticiones)%n", nombre, rps, segundos, total);
        Resultado resultado = new Resultado();
        List<CompletableFuture<Void>> pendientes = Collections.synchronizedList(new ArrayList<>());
        ScheduledExecutorService reloj = Executors.newSingleThreadScheduledExecutor();
        long inicio = System.nanoTime();
        for (int i = 0; i < total; i++) {
            int indice = i;
            reloj.schedule(() -> pendientes.add(enviar(peticiones.apply(indice), resultado)),
                    i * 1_000_000_000L / rps, TimeUnit.NANOSECONDS);
        }
        reloj.shutdown();
        esperar(reloj);
        CompletableFuture.allOf(pendientes.toArray(CompletableFuture[]::new)).join();
        resultado.duracionMs((System.nanoTime() - inicio) / 1_000_000);
        return resultado;
    }

    private CompletableFuture<Void> enviar(HttpRequest peticion, Resultado resultado) {
        long inicio = System.nanoTime();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString())
                .handle((respuesta, error) -> {
                    long ms = (System.nanoTime() - inicio) / 1_000_000;
                    resultado.registrar(ms, error == null ? respuesta : null);
                    return null;
                });
    }

    private HttpRequest radicacion(int i) {
        String asegurado = ASEGURADOS[i % ASEGURADOS.length];
        String cufe = UUID.randomUUID().toString().replace("-", "");
        String cuerpo = """
                {"asegurado":"%s","cufe":"%s","nit_prestador":"900123456-7","cups":"890202","cantidad":1,
                 "diagnostico":"M54.5","fecha_servicio":"2026-12-01","fecha_factura":"2026-12-01",
                 "valor_pagado":200000}""".formatted(asegurado, cufe);
        return HttpRequest.newBuilder(URI.create(urlBase + "/reembolsos"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("X-Usuario", "asegurado:" + asegurado)
                .header("Idempotency-Key", "carga-" + cufe)
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
    }

    private HttpRequest consulta(String ruta) {
        return HttpRequest.newBuilder(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(30))
                .header("X-Usuario", "auditor:AM-07")
                .GET()
                .build();
    }

    private static void esperar(ScheduledExecutorService reloj) {
        try {
            reloj.awaitTermination(10, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Medición interrumpida", e);
        }
    }
}
