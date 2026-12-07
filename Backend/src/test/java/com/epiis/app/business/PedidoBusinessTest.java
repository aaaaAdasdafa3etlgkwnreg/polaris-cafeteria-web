package com.epiis.app.business;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epiis.app.dataaccess.EmpleadoRepository;
import com.epiis.app.dataaccess.PedidoItemRepository;
import com.epiis.app.dataaccess.PedidoRepository;
import com.epiis.app.dataaccess.ProductoRepository;
import com.epiis.app.dto.DtoPedido;
import com.epiis.app.dto.DtoPedidoItemDetalle;
import com.epiis.app.entity.Empleado;
import com.epiis.app.entity.Pedido;
import com.epiis.app.entity.Producto;

@ExtendWith(MockitoExtension.class)
class PedidoBusinessTest {

    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private EmpleadoRepository empleadoRepository;
    @Mock
    private PedidoItemRepository pedidoItemRepository;
    @Mock
    private ProductoRepository productoRepository;

    private PedidoBusiness pedidoBusiness;
    private Empleado empleadoBase;

    @BeforeEach
    void setUp() {
        pedidoBusiness = new PedidoBusiness(
                pedidoRepository, empleadoRepository, pedidoItemRepository, productoRepository);

        empleadoBase = new Empleado();
        empleadoBase.setIdEmpleado("11111111-1111-1111-1111-111111111111");
        empleadoBase.setNombre("Pedro");
    }

    @Test
    void insertDebeRechazarPedidoSinItems() {
        DtoPedido dto = new DtoPedido();
        dto.setNombreCliente("Juan Perez");
        dto.setTipoPedido("LLEVAR");
        dto.setMetodoPago("EFECTIVO");
        dto.setItems(List.of());

        assertThrows(IllegalArgumentException.class, () -> pedidoBusiness.insert(dto));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void insertDebeRechazarCantidadMenorOIgualACero() {
        when(empleadoRepository.findById("11111111-1111-1111-1111-111111111111"))
                .thenReturn(Optional.of(empleadoBase));

        DtoPedidoItemDetalle item = new DtoPedidoItemDetalle();
        item.setIdProducto("prod-1");
        item.setCantidad(0);

        DtoPedido dto = new DtoPedido();
        dto.setNombreCliente("Juan Perez");
        dto.setTipoPedido("LLEVAR");
        dto.setMetodoPago("YAPE");
        dto.setItems(List.of(item));

        assertThrows(IllegalArgumentException.class, () -> pedidoBusiness.insert(dto));
    }

    @Test
    void insertDebeRechazarStockInsuficiente() {
        when(empleadoRepository.findById("11111111-1111-1111-1111-111111111111"))
                .thenReturn(Optional.of(empleadoBase));

        Producto producto = new Producto();
        producto.setIdProducto("prod-1");
        producto.setNombre("Waffle Supremo");
        producto.setDisponible(true);
        producto.setPrecioBase(10.0);
        producto.setStock(2);

        when(productoRepository.findById("prod-1")).thenReturn(Optional.of(producto));

        DtoPedidoItemDetalle item = new DtoPedidoItemDetalle();
        item.setIdProducto("prod-1");
        item.setCantidad(5);

        DtoPedido dto = new DtoPedido();
        dto.setNombreCliente("Juan Perez");
        dto.setTipoPedido("MESA");
        dto.setMesa(2);
        dto.setMetodoPago("EFECTIVO");
        dto.setItems(List.of(item));

        assertThrows(IllegalStateException.class, () -> pedidoBusiness.insert(dto));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void insertDebeRecalcularTotalDesdeMySQLYDescontarStock() {
        when(empleadoRepository.findById("11111111-1111-1111-1111-111111111111"))
                .thenReturn(Optional.of(empleadoBase));

        Producto cappuccino = new Producto();
        cappuccino.setIdProducto("prod-cafe");
        cappuccino.setNombre("Cappuccino");
        cappuccino.setDisponible(true);
        cappuccino.setPrecioBase(8.0);
        cappuccino.setStock(10);

        when(productoRepository.findById("prod-cafe")).thenReturn(Optional.of(cappuccino));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        DtoPedidoItemDetalle item = new DtoPedidoItemDetalle();
        item.setIdProducto("prod-cafe");
        item.setCantidad(3);
        item.setPrecioUnitarioFinal(new BigDecimal("0.01")); // Intento de manipulación desde cliente

        DtoPedido dto = new DtoPedido();
        dto.setNombreCliente("Maria Lopez");
        dto.setTipoPedido("MESA");
        dto.setMesa(4);
        dto.setMetodoPago("YAPE");
        dto.setTotalPagar(new BigDecimal("0.03")); // Total manipulado desde cliente
        dto.setItems(List.of(item));

        DtoPedido resultado = pedidoBusiness.insert(dto);

        assertNotNull(resultado.getIdPedido());
        assertEquals(0, new BigDecimal("24.00").compareTo(resultado.getTotalPagar()));
        assertEquals(7, cappuccino.getStock());
        verify(productoRepository).save(cappuccino);
        verify(pedidoRepository).save(any(Pedido.class));
    }
}
