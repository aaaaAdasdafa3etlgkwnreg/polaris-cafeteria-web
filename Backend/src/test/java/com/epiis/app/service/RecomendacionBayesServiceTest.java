package com.epiis.app.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epiis.app.dataaccess.PedidoRepository;
import com.epiis.app.dataaccess.ProductoRepository;
import com.epiis.app.dto.ClimaActualDto;
import com.epiis.app.dto.ClimaActualDto.EstadoClima;
import com.epiis.app.dto.PrevisionInsumoDto;
import com.epiis.app.dto.RecomendacionProductoDto;
import com.epiis.app.entity.Categoria;
import com.epiis.app.entity.Producto;

@ExtendWith(MockitoExtension.class)
class RecomendacionBayesServiceTest {

    @Mock
    private OpenMeteoService openMeteoService;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private PedidoRepository pedidoRepository;

    @Test
    @SuppressWarnings("unchecked")
    void recomendarParaCarritoPriorizaBebidasCalientesEnClimaFrio() {
        Categoria catCafe = new Categoria();
        catCafe.setIdCategoria("cat-cafe");
        catCafe.setNombre("Cafés");

        Categoria catFrappe = new Categoria();
        catFrappe.setIdCategoria("cat-frappe");
        catFrappe.setNombre("Frappes");

        Producto cappuccino = new Producto();
        cappuccino.setIdProducto("p-cafe");
        cappuccino.setNombre("Cappuccino");
        cappuccino.setCategoria(catCafe);
        cappuccino.setDisponible(true);
        cappuccino.setPrecioBase(8.0);
        cappuccino.setStock(20);

        Producto frappe = new Producto();
        frappe.setIdProducto("p-frappe");
        frappe.setNombre("Frappe de Fresa");
        frappe.setCategoria(catFrappe);
        frappe.setDisponible(true);
        frappe.setPrecioBase(9.0);
        frappe.setStock(20);

        when(openMeteoService.obtenerClimaAbancay()).thenReturn(
                new ClimaActualDto("Abancay", -13.6339, -72.8814, 10.5, 0.0, 3, EstadoClima.FRIO, "OPEN_METEO")
        );
        when(productoRepository.findAllWithCategoria()).thenReturn(List.of(frappe, cappuccino));
        when(pedidoRepository.findAllWithDetalles()).thenReturn(List.of());

        RecomendacionBayesService service = new RecomendacionBayesService(
                openMeteoService, productoRepository, pedidoRepository);

        Map<String, Object> resp = service.recomendarParaCarrito(List.of(), 2);
        List<RecomendacionProductoDto> recs = (List<RecomendacionProductoDto>) resp.get("recomendaciones");

        assertEquals(2, recs.size());
        assertEquals("Cappuccino", recs.get(0).getNombre());
        assertTrue(recs.get(0).getProbabilidadBayes() > recs.get(1).getProbabilidadBayes());
    }

    @Test
    @SuppressWarnings("unchecked")
    void previsionInsumosDetectaAlertaStockBajo() {
        Categoria catWaffle = new Categoria();
        catWaffle.setIdCategoria("cat-waffle");
        catWaffle.setNombre("Waffles");

        Producto waffle = new Producto();
        waffle.setIdProducto("p-waffle");
        waffle.setNombre("Waffle Supremo");
        waffle.setCategoria(catWaffle);
        waffle.setDisponible(true);
        waffle.setPrecioBase(10.0);
        waffle.setStock(1);

        when(openMeteoService.obtenerClimaAbancay()).thenReturn(
                new ClimaActualDto("Abancay", -13.6339, -72.8814, 12.0, 2.5, 61, EstadoClima.LLUVIOSO, "OPEN_METEO")
        );
        when(productoRepository.findAllWithCategoria()).thenReturn(List.of(waffle));
        when(pedidoRepository.findAllWithDetalles()).thenReturn(List.of());

        RecomendacionBayesService service = new RecomendacionBayesService(
                openMeteoService, productoRepository, pedidoRepository);

        Map<String, Object> resp = service.previsionInsumosCocina(2);
        List<PrevisionInsumoDto> prevs = (List<PrevisionInsumoDto>) resp.get("previsiones");

        assertEquals(1, prevs.size());
        assertTrue(prevs.get(0).isAlertaStockBajo());
        assertEquals("ALTA", prevs.get(0).getNivelDemanda());
    }
}
