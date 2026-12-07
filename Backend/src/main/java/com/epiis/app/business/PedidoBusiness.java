package com.epiis.app.business;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.epiis.app.dataaccess.EmpleadoRepository;
import com.epiis.app.dataaccess.PedidoItemRepository;
import com.epiis.app.dataaccess.PedidoRepository;
import com.epiis.app.dataaccess.ProductoRepository;
import com.epiis.app.dto.DtoPedido;
import com.epiis.app.dto.DtoPedidoDetalle;
import com.epiis.app.dto.DtoPedidoItemDetalle;
import com.epiis.app.entity.Empleado;
import com.epiis.app.entity.Pedido;
import com.epiis.app.entity.PedidoItem;
import com.epiis.app.entity.Producto;

@Service
public class PedidoBusiness {

    private final PedidoRepository pedidoRepository;
    private final EmpleadoRepository empleadoRepository;
    private final PedidoItemRepository pedidoItemRepository;
    private final ProductoRepository productoRepository;

    public PedidoBusiness(PedidoRepository pedidoRepository,
                          EmpleadoRepository empleadoRepository,
                          PedidoItemRepository pedidoItemRepository,
                          ProductoRepository productoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.empleadoRepository = empleadoRepository;
        this.pedidoItemRepository = pedidoItemRepository;
        this.productoRepository = productoRepository;
    }

    /**
     * Inserta un pedido validando items no vacíos, cantidades positivas, disponibilidad,
     * descuento transaccional de stock y recálculo estricto del total desde MySQL.
     */
    @Transactional
    public DtoPedido insert(DtoPedido dto) {
        if (dto == null) {
            throw new IllegalArgumentException("El pedido no puede ser nulo");
        }
        if (dto.getNombreCliente() == null || dto.getNombreCliente().trim().isEmpty()) {
            throw new IllegalArgumentException("El nombre del cliente es obligatorio");
        }
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new IllegalArgumentException("El pedido debe incluir al menos un producto");
        }

        Timestamp now = new Timestamp(System.currentTimeMillis());
        Empleado empleado = empleadoRepository.findById("11111111-1111-1111-1111-111111111111")
                .orElseThrow(() -> new RuntimeException("Empleado no encontrado"));

        String tipoPedidoStr = dto.getTipoPedido() == null ? "MESA" : dto.getTipoPedido().trim().toUpperCase();
        String metodoPagoStr = dto.getMetodoPago() == null ? "EFECTIVO" : dto.getMetodoPago().trim().toUpperCase();

        Pedido.TipoPedido tipoPedido = Pedido.TipoPedido.valueOf(tipoPedidoStr);
        Pedido.MetodoPago metodoPago = Pedido.MetodoPago.valueOf(metodoPagoStr);

        if (tipoPedido == Pedido.TipoPedido.MESA && (dto.getMesa() == null || dto.getMesa() <= 0)) {
            throw new IllegalArgumentException("Debe indicar un número de mesa válido para pedidos en MESA");
        }

        Pedido pedido = new Pedido();
        pedido.setIdPedido(UUID.randomUUID().toString());
        pedido.setEmpleado(empleado);
        pedido.setNombreCliente(dto.getNombreCliente().trim());
        pedido.setTipoPedido(tipoPedido);
        pedido.setMetodoPago(metodoPago);
        pedido.setMesa(tipoPedido == Pedido.TipoPedido.MESA ? dto.getMesa() : null);
        pedido.setEstado(Pedido.EstadoPedido.ESPERA);
        pedido.setCreatedAt(now);
        pedido.setUpdatedAt(now);

        BigDecimal totalCalculado = BigDecimal.ZERO;
        List<PedidoItem> itemsEntities = new ArrayList<>();
        List<DtoPedidoItemDetalle> itemsRespuesta = new ArrayList<>();

        for (DtoPedidoItemDetalle itemDto : dto.getItems()) {
            if (itemDto == null || itemDto.getIdProducto() == null || itemDto.getIdProducto().trim().isEmpty()) {
                throw new IllegalArgumentException("Cada ítem del pedido debe especificar idProducto");
            }
            if (itemDto.getCantidad() == null || itemDto.getCantidad() <= 0) {
                throw new IllegalArgumentException("La cantidad de cada producto debe ser mayor a cero");
            }

            Producto producto = productoRepository.findById(itemDto.getIdProducto().trim())
                    .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + itemDto.getIdProducto()));

            if (!Boolean.TRUE.equals(producto.getDisponible())) {
                throw new IllegalStateException("Producto no disponible: " + producto.getNombre());
            }

            int stockActual = producto.getStock() != null ? producto.getStock() : 0;
            if (stockActual < itemDto.getCantidad()) {
                throw new IllegalStateException("Stock insuficiente para " + producto.getNombre()
                        + ". Disponible: " + stockActual + ", solicitado: " + itemDto.getCantidad());
            }

            // Descuento transaccional de stock
            producto.setStock(stockActual - itemDto.getCantidad());
            productoRepository.save(producto);

            // Recálculo estricto desde precio real en BD (ignora precios manipulados desde cliente)
            double precioBase = producto.getPrecioBase() != null ? producto.getPrecioBase() : 0.0;
            BigDecimal precioUnitarioReal = BigDecimal.valueOf(precioBase).setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = precioUnitarioReal.multiply(BigDecimal.valueOf(itemDto.getCantidad()));
            totalCalculado = totalCalculado.add(subtotal);

            PedidoItem itemEntity = new PedidoItem();
            itemEntity.setIdItem(UUID.randomUUID().toString());
            itemEntity.setPedido(pedido);
            itemEntity.setProducto(producto);
            itemEntity.setCantidad(itemDto.getCantidad());
            itemEntity.setPrecioUnitarioFinal(precioUnitarioReal);
            itemEntity.setAcompanamientos(construirAcompanamientosTexto(itemDto));
            itemEntity.setCreatedAt(now);
            itemEntity.setUpdatedAt(now);
            itemsEntities.add(itemEntity);

            DtoPedidoItemDetalle respItem = new DtoPedidoItemDetalle();
            respItem.setIdItem(itemEntity.getIdItem());
            respItem.setIdProducto(producto.getIdProducto());
            respItem.setNombreProducto(producto.getNombre());
            respItem.setCantidad(itemEntity.getCantidad());
            respItem.setPrecioUnitarioFinal(precioUnitarioReal);
            respItem.setAcompanamientos(itemEntity.getAcompanamientos());
            parseAcompanamientos(itemEntity.getAcompanamientos(), respItem);
            itemsRespuesta.add(respItem);
        }

        BigDecimal totalFinal = totalCalculado.setScale(2, RoundingMode.HALF_UP);
        pedido.setTotalPagar(totalFinal.doubleValue());
        pedido.setItems(itemsEntities);

        pedidoRepository.save(pedido);

        dto.setIdPedido(pedido.getIdPedido());
        dto.setEstado(pedido.getEstado().name());
        dto.setTotalPagar(totalFinal);
        dto.setItems(itemsRespuesta);
        dto.setCreatedAt(pedido.getCreatedAt());

        return dto;
    }

    private String construirAcompanamientosTexto(DtoPedidoItemDetalle itemDto) {
        if (itemDto.getAcompanamientos() != null && !itemDto.getAcompanamientos().trim().isEmpty()) {
            return itemDto.getAcompanamientos().trim();
        }
        List<String> partes = new ArrayList<>();
        if (itemDto.getToppings() != null && !itemDto.getToppings().isEmpty()) {
            partes.add("Toppings: " + String.join(", ", itemDto.getToppings()));
        }
        if (itemDto.getSalsas() != null && !itemDto.getSalsas().isEmpty()) {
            partes.add("Salsas: " + String.join(", ", itemDto.getSalsas()));
        }
        return String.join(" | ", partes);
    }

    @Transactional(readOnly = true)
    public List<DtoPedido> getAll() {
        List<DtoPedido> lista = new ArrayList<>();
        for (Pedido p : pedidoRepository.findAllWithDetalles()) {
            lista.add(mapearPedidoADto(p));
        }
        return lista;
    }

    @Transactional(readOnly = true)
    public List<DtoPedido> getPedidosByCliente(String nombreCliente) {
        List<DtoPedido> lista = new ArrayList<>();
        List<Pedido> pedidos = pedidoRepository.findByNombreClienteWithItems(nombreCliente);
        for (Pedido p : pedidos) {
            lista.add(mapearPedidoADto(p));
        }
        return lista;
    }

    private DtoPedido mapearPedidoADto(Pedido p) {
        DtoPedido dto = new DtoPedido();
        dto.setIdPedido(p.getIdPedido());

        if (p.getEmpleado() != null) {
            dto.setIdEmpleado(p.getEmpleado().getIdEmpleado());
        }
        dto.setNombreCliente(p.getNombreCliente());
        dto.setTipoPedido(p.getTipoPedido() != null ? p.getTipoPedido().name() : null);
        dto.setMetodoPago(p.getMetodoPago() != null ? p.getMetodoPago().name() : null);
        dto.setEstado(p.getEstado() != null ? p.getEstado().name() : null);
        dto.setMesa(p.getMesa());
        dto.setTotalPagar(p.getTotalPagar() != null
                ? BigDecimal.valueOf(p.getTotalPagar())
                : BigDecimal.ZERO);
        dto.setMotivoCancelacion(p.getMotivoCancelacion());
        dto.setCreatedAt(p.getCreatedAt());

        if (p.getItems() != null && !p.getItems().isEmpty()) {
            List<DtoPedidoItemDetalle> itemsDto = p.getItems().stream().map(pi -> {
                DtoPedidoItemDetalle itemDto = new DtoPedidoItemDetalle();
                itemDto.setIdItem(pi.getIdItem());
                itemDto.setIdProducto(pi.getProducto() != null ? pi.getProducto().getIdProducto() : null);
                itemDto.setNombreProducto(pi.getProducto() != null ? pi.getProducto().getNombre() : "Producto descontinuado");
                itemDto.setCantidad(pi.getCantidad());
                itemDto.setPrecioUnitarioFinal(pi.getPrecioUnitarioFinal());
                itemDto.setAcompanamientos(pi.getAcompanamientos());
                parseAcompanamientos(pi.getAcompanamientos(), itemDto);
                return itemDto;
            }).collect(Collectors.toList());
            dto.setItems(itemsDto);
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public String getEstadoPorId(String idPedido) {
        return pedidoRepository.obtenerEstadoPorId(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"))
                .name();
    }

    @Transactional
    public void cambiarEstado(String idPedido, String nuevoEstado) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
        pedido.setEstado(Pedido.EstadoPedido.valueOf(nuevoEstado.toUpperCase()));
        pedido.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
        pedidoRepository.save(pedido);
    }

    @Transactional
    public void solicitarCancelacion(String idPedido, String motivo) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
        if (pedido.getEstado() != Pedido.EstadoPedido.ESPERA && pedido.getEstado() != Pedido.EstadoPedido.PREPARACION) {
            throw new RuntimeException("Solo se puede solicitar cancelación en espera o preparación");
        }
        pedido.setEstado(Pedido.EstadoPedido.SOLICITUD_CANCELACION);
        pedido.setMotivoCancelacion(motivo);
        pedido.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
        pedidoRepository.save(pedido);
    }

    @Transactional
    public void responderCancelacion(String idPedido, boolean aprobado) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
        if (pedido.getEstado() != Pedido.EstadoPedido.SOLICITUD_CANCELACION) {
            throw new RuntimeException("El pedido no tiene una solicitud de cancelación activa");
        }
        if (aprobado) {
            pedido.setEstado(Pedido.EstadoPedido.CANCELADO);
        } else {
            pedido.setEstado(Pedido.EstadoPedido.PREPARACION);
            pedido.setMotivoCancelacion("CANCELACION_RECHAZADA");
        }
        pedido.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
        pedidoRepository.save(pedido);
    }

    @Transactional
    public void finalizarPedido(String idPedido) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
        if (pedido.getEstado() != Pedido.EstadoPedido.LISTO) {
            throw new RuntimeException("Solo se puede finalizar un pedido listo");
        }
        pedido.setEstado(Pedido.EstadoPedido.FINALIZADO);
        pedido.setUpdatedAt(new Timestamp(System.currentTimeMillis()));
        pedidoRepository.save(pedido);
    }

    @Transactional(readOnly = true)
    public Pedido obtenerPedidoPorId(String idPedido) {
        return pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
    }

    @Transactional(readOnly = true)
    public DtoPedidoDetalle getPedidoConDetalle(String idPedido) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
        DtoPedidoDetalle detalle = new DtoPedidoDetalle();
        detalle.setIdPedido(pedido.getIdPedido());
        detalle.setNombreCliente(pedido.getNombreCliente());
        detalle.setEstado(pedido.getEstado().name());
        detalle.setTipoPedido(pedido.getTipoPedido().name());
        detalle.setMetodoPago(pedido.getMetodoPago().name());
        detalle.setMesa(pedido.getMesa());
        detalle.setTotalPagar(pedido.getTotalPagar() != null
                ? BigDecimal.valueOf(pedido.getTotalPagar())
                : BigDecimal.ZERO);

        List<PedidoItem> items = pedidoItemRepository.findByPedidoIdPedido(idPedido);
        List<DtoPedidoItemDetalle> itemsDto = new ArrayList<>();

        for (PedidoItem pi : items) {
            DtoPedidoItemDetalle itemDto = new DtoPedidoItemDetalle();
            itemDto.setIdItem(pi.getIdItem());
            itemDto.setIdProducto(pi.getProducto() != null ? pi.getProducto().getIdProducto() : null);
            itemDto.setNombreProducto(pi.getProducto() != null ? pi.getProducto().getNombre() : "Producto descontinuado");
            itemDto.setCantidad(pi.getCantidad());
            itemDto.setPrecioUnitarioFinal(pi.getPrecioUnitarioFinal());
            itemDto.setAcompanamientos(pi.getAcompanamientos());
            parseAcompanamientos(pi.getAcompanamientos(), itemDto);
            itemsDto.add(itemDto);
        }
        detalle.setItems(itemsDto);
        return detalle;
    }

    private void parseAcompanamientos(String acompanamientosTexto, DtoPedidoItemDetalle itemDto) {
        try {
            if (acompanamientosTexto == null || acompanamientosTexto.trim().isEmpty()) {
                itemDto.setToppings(new ArrayList<>());
                itemDto.setToppingsIds(new ArrayList<>());
                itemDto.setSalsas(new ArrayList<>());
                itemDto.setSalsasIds(new ArrayList<>());
                return;
            }

            List<String> toppingNames = new ArrayList<>();
            List<String> salsaNames = new ArrayList<>();

            String[] partes = acompanamientosTexto.split("\\|");
            for (String parte : partes) {
                parte = parte.trim();

                if (parte.startsWith("Toppings:")) {
                    String toppingsText = parte.substring("Toppings:".length()).trim();
                    for (String topping : toppingsText.split(",")) {
                        if (!topping.trim().isEmpty()) {
                            toppingNames.add(topping.trim());
                        }
                    }
                } else if (parte.startsWith("Salsas:")) {
                    String salsasText = parte.substring("Salsas:".length()).trim();
                    for (String salsa : salsasText.split(",")) {
                        if (!salsa.trim().isEmpty()) {
                            salsaNames.add(salsa.trim());
                        }
                    }
                }
            }

            itemDto.setToppings(toppingNames);
            itemDto.setToppingsIds(new ArrayList<>());
            itemDto.setSalsas(salsaNames);
            itemDto.setSalsasIds(new ArrayList<>());
        } catch (Exception e) {
            itemDto.setToppings(new ArrayList<>());
            itemDto.setToppingsIds(new ArrayList<>());
            itemDto.setSalsas(new ArrayList<>());
            itemDto.setSalsasIds(new ArrayList<>());
        }
    }
}
