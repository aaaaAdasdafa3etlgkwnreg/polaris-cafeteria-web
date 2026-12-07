package com.epiis.app.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PrevisionInsumoDto {
    private String idProducto;
    private String nombre;
    private String categoria;
    private int stockActual;
    private double demandaBaseDiaria;
    private int demandaEstimada;
    private double factorClimatico;
    private String nivelDemanda;
    private boolean alertaStockBajo;
}
