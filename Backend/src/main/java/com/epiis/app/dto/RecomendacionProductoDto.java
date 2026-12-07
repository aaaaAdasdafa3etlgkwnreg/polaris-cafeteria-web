package com.epiis.app.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RecomendacionProductoDto {
    private String idProducto;
    private String nombre;
    private String categoria;
    private Double precioBase;
    private Integer stock;
    private double probabilidadBayes;
    private double scorePorcentaje;
    private String estadoClima;
    private String motivo;
}
