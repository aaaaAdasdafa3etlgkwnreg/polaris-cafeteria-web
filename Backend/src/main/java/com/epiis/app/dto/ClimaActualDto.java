package com.epiis.app.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClimaActualDto {

    public enum EstadoClima {
        FRIO,
        TEMPLADO,
        CALUROSO,
        LLUVIOSO
    }

    private String ciudad;
    private double latitud;
    private double longitud;
    private double temperaturaC;
    private double precipitacionMm;
    private int weatherCode;
    private EstadoClima estado;
    private String fuente;
}
