package com.epiis.app.business;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.epiis.app.dataaccess.PedidoItemRepository;
import com.epiis.app.dataaccess.PedidoRepository;
import com.epiis.app.dataaccess.ProductoRepository;
import com.epiis.app.dto.DtoPedidoItem;
import com.epiis.app.entity.Pedido;
import com.epiis.app.entity.PedidoItem;
import com.epiis.app.entity.Producto;

@Service
public class PedidoItemBusiness {

    private final PedidoItemRepository pedidoItemRepository;
    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;

    @Autowired
    public PedidoItemBusiness(PedidoItemRepository pedidoItemRepository,
                              PedidoRepository pedidoRepository,
                              ProductoRepository productoRepository) {
        this.pedidoItemRepository = pedidoItemRepository;
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<PedidoItem> getByPedidoId(String idPedido) {
        return pedidoItemRepository.findByPedidoIdPedido(idPedido);
    }

    @Transactional(readOnly = true)
    public List<PedidoItem> getAll() {
        return pedidoItemRepository.findAll();
    }

    @Transactional
    public PedidoItem insert(String idPedido, DtoPedidoItem dto) {
        if (dto == null || dto.getIdProducto() == null || dto.getIdProducto().trim().isEmpty()) {
            throw new IllegalArgumentException("El idProducto es obligatorio");
        }
        if (dto.getCantidad() == null || dto.getCantidad() <= 0) {
            throw new IllegalArgumentException("La cantidad del ítem debe ser mayor a cero");
        }

        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + idPedido));

        Producto producto = productoRepository.findById(dto.getIdProducto().trim())
                .orElseThrow(() -> new RuntimeException("Producto no encontrado: " + dto.getIdProducto()));

        if (!Boolean.TRUE.equals(producto.getDisponible())) {
            throw new IllegalStateException("Producto no disponible: " + producto.getNombre());
        }

        int stockActual = producto.getStock() != null ? producto.getStock() : 0;
        if (stockActual < dto.getCantidad()) {
            throw new IllegalStateException("Stock insuficiente para " + producto.getNombre());
        }

        producto.setStock(stockActual - dto.getCantidad());
        productoRepository.save(producto);

        BigDecimal precioReal = BigDecimal.valueOf(producto.getPrecioBase() != null ? producto.getPrecioBase() : 0.0)
                .setScale(2, RoundingMode.HALF_UP);

        PedidoItem pedidoItem = new PedidoItem();
        pedidoItem.setIdItem(UUID.randomUUID().toString());
        pedidoItem.setProducto(producto);
        pedidoItem.setPedido(pedido);
        pedidoItem.setCantidad(dto.getCantidad());
        pedidoItem.setPrecioUnitarioFinal(precioReal);
        pedidoItem.setAcompanamientos(dto.getAcompanamientos());

        Timestamp ahora = new Timestamp(System.currentTimeMillis());
        pedidoItem.setCreatedAt(ahora);
        pedidoItem.setUpdatedAt(ahora);

        PedidoItem guardado = pedidoItemRepository.save(pedidoItem);
        recalcularTotalPedido(pedido);
        return guardado;
    }

    @Transactional
    public PedidoItem update(String idItem, DtoPedidoItem dto) {
        if (dto == null || dto.getCantidad() == null || dto.getCantidad() <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a cero");
        }

        PedidoItem item = pedidoItemRepository.findById(idItem)
                .orElseThrow(() -> new RuntimeException("Item no encontrado: " + idItem));

        Producto producto = item.getProducto();
        if (producto != null) {
            int diferencia = dto.getCantidad() - item.getCantidad();
            int stockActual = producto.getStock() != null ? producto.getStock() : 0;
            if (diferencia > 0 && stockActual < diferencia) {
                throw new IllegalStateException("Stock insuficiente para aumentar cantidad de " + producto.getNombre());
            }
            producto.setStock(stockActual - diferencia);
            productoRepository.save(producto);

            BigDecimal precioReal = BigDecimal.valueOf(producto.getPrecioBase() != null ? producto.getPrecioBase() : 0.0)
                    .setScale(2, RoundingMode.HALF_UP);
            item.setPrecioUnitarioFinal(precioReal);
        }

        item.setCantidad(dto.getCantidad());
        item.setAcompanamientos(dto.getAcompanamientos());
        item.setUpdatedAt(new Timestamp(System.currentTimeMillis()));

        PedidoItem actualizado = pedidoItemRepository.save(item);
        if (item.getPedido() != null) {
            recalcularTotalPedido(item.getPedido());
        }
        return actualizado;
    }

    @Transactional
    public void delete(String idItem) {
        PedidoItem item = pedidoItemRepository.findById(idItem).orElse(null);
        if (item != null) {
            Producto producto = item.getProducto();
            if (producto != null) {
                int stockActual = producto.getStock() != null ? producto.getStock() : 0;
                producto.setStock(stockActual + item.getCantidad());
                productoRepository.save(producto);
            }
            Pedido pedido = item.getPedido();
            pedidoItemRepository.deleteById(idItem);
            if (pedido != null) {
                recalcularTotalPedido(pedido);
            }
        }
    }

    private void recalcularTotalPedido(Pedido pedido) {
        List<PedidoItem> items = pedidoItemRepository.findByPedidoIdPedido(pedido.getIdPedido());
        BigDecimal total = BigDecimal.ZERO;
        for (PedidoItem pi : items) {
            BigDecimal precio = pi.getPrecioUnitarioFinal() != null ? pi.getPrecioUnitarioFinal() : BigDecimal.ZERO;
            total = total.add(precio.multiply(BigDecimal.valueOf(pi.getCantidad())));
        }
        pedido.setTotalPagar(total.setScale(2, RoundingMode.HALF_UP).doubleValue());
        pedido.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
        pedidoRepository.save(pedido);
    }
}
