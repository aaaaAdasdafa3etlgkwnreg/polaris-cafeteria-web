package com.epiis.app.service;

import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.epiis.app.dto.ClimaActualDto;
import com.epiis.app.dto.ClimaActualDto.EstadoClima;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Cliente HTTP para Open-Meteo enfocado en Abancay (Apurímac, Perú).
 * Incluye timeout corto (3s) y fallback local ante ausencia de conectividad.
 */
@Service
public class OpenMeteoService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${open-meteo.api.url:https://api.open-meteo.com/v1/forecast}")
    private String apiUrl;

    @Value("${open-meteo.abancay.lat:-13.6339}")
    private double latitud;

    @Value("${open-meteo.abancay.lon:-72.8814}")
    private double longitud;

    @Value("${open-meteo.timeout.ms:3000}")
    private long timeoutMs;

    @Autowired
    public OpenMeteoService(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    public ClimaActualDto obtenerClimaAbancay() {
        try {
            String url = String.format(
                    "%s?latitude=%s&longitude=%s&current=temperature_2m,precipitation,weather_code&timezone=America/Lima",
                    apiUrl, latitud, longitud);

            String json = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(timeoutMs > 0 ? timeoutMs : 3000))
                    .block();

            if (json == null || json.isBlank()) {
                return crearFallbackLocal();
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> root = objectMapper.readValue(json, Map.class);
            @SuppressWarnings("unchecked")
            Map<String, Object> current = (Map<String, Object>) root.get("current");
            if (current == null) {
                return crearFallbackLocal();
            }

            double tempC = toDouble(current.get("temperature_2m"), 17.5);
            double precipitacion = toDouble(current.get("precipitation"), 0.0);
            int weatherCode = toInt(current.get("weather_code"), 0);

            EstadoClima estado = clasificarClima(tempC, precipitacion, weatherCode);

            return new ClimaActualDto(
                    "Abancay",
                    latitud,
                    longitud,
                    tempC,
                    precipitacion,
                    weatherCode,
                    estado,
                    "OPEN_METEO"
            );
        } catch (Exception ex) {
            return crearFallbackLocal();
        }
    }

    public EstadoClima clasificarClima(double temperaturaC, double precipitacionMm, int weatherCode) {
        boolean codigoLluvia = (weatherCode >= 51 && weatherCode <= 67)
                || (weatherCode >= 80 && weatherCode <= 82)
                || (weatherCode >= 95 && weatherCode <= 99);
        if (precipitacionMm > 0.2 || codigoLluvia) {
            return EstadoClima.LLUVIOSO;
        }
        if (temperaturaC < 14.0) {
            return EstadoClima.FRIO;
        }
        if (temperaturaC >= 22.0) {
            return EstadoClima.CALUROSO;
        }
        return EstadoClima.TEMPLADO;
    }

    private ClimaActualDto crearFallbackLocal() {
        return new ClimaActualDto(
                "Abancay",
                latitud,
                longitud,
                17.5,
                0.0,
                0,
                EstadoClima.TEMPLADO,
                "FALLBACK_LOCAL"
        );
    }

    private double toDouble(Object value, double defaultVal) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return value != null ? Double.parseDouble(value.toString()) : defaultVal;
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    private int toInt(Object value, int defaultVal) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return value != null ? Integer.parseInt(value.toString()) : defaultVal;
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }
}
