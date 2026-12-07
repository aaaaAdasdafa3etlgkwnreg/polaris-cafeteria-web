package com.epiis.app.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.epiis.app.dataaccess.PedidoRepository;
import com.epiis.app.dataaccess.ProductoRepository;
import com.epiis.app.dto.ClimaActualDto;
import com.epiis.app.dto.ClimaActualDto.EstadoClima;
import com.epiis.app.dto.PrevisionInsumoDto;
import com.epiis.app.dto.RecomendacionProductoDto;
import com.epiis.app.entity.Pedido;
import com.epiis.app.entity.Pedido.EstadoPedido;
import com.epiis.app.entity.PedidoItem;
import com.epiis.app.entity.Producto;

/**
 * Motor predictivo basado en el Teorema de Bayes con Suavizado de Laplace (alpha = 1.0)
 * que combina el historial de pedidos con el estado climático actual de Abancay.
 */
@Service
public class RecomendacionBayesService {

    private static final double ALPHA_LAPLACE = 1.0;
    private static final int NUM_ESTADOS_CLIMA = EstadoClima.values().length;

    private final OpenMeteoService openMeteoService;
    private final ProductoRepository productoRepository;
    private final PedidoRepository pedidoRepository;

    @Autowired
    public RecomendacionBayesService(OpenMeteoService openMeteoService,
                                     ProductoRepository productoRepository,
                                     PedidoRepository pedidoRepository) {
        this.openMeteoService = openMeteoService;
        this.productoRepository = productoRepository;
        this.pedidoRepository = pedidoRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> recomendarParaCarrito(List<String> idsEnCarrito, int limit) {
        ClimaActualDto clima = openMeteoService.obtenerClimaAbancay();
        List<Producto> productos = productoRepository.findAllWithCategoria();
        List<Pedido> pedidos = pedidoRepository.findAllWithDetalles();

        Set<String> excluidos = new HashSet<>();
        if (idsEnCarrito != null) {
            for (String id : idsEnCarrito) {
                if (id != null && !id.isBlank()) {
                    excluidos.add(id.trim());
                }
            }
        }

        List<Producto> candidatos = new ArrayList<>();
        for (Producto p : productos) {
            boolean disponible = Boolean.TRUE.equals(p.getDisponible());
            int stock = p.getStock() != null ? p.getStock() : 0;
            if (disponible && stock > 0 && !excluidos.contains(p.getIdProducto())) {
                candidatos.add(p);
            }
        }

        if (candidatos.isEmpty()) {
            return Map.of(
                    "clima", clima,
                    "recomendaciones", List.of()
            );
        }

        EstadisticasHistoricas stats = construirEstadisticas(pedidos, productos.size());
        Map<String, Double> scoresNoNormalizados = new HashMap<>();
        double sumaPosterior = 0.0;

        for (Producto p : candidatos) {
            double posterior = calcularScoreBayesiano(p, clima.getEstado(), stats);
            scoresNoNormalizados.put(p.getIdProducto(), posterior);
            sumaPosterior += posterior;
        }

        List<RecomendacionProductoDto> resultado = new ArrayList<>();
        for (Producto p : candidatos) {
            double raw = scoresNoNormalizados.getOrDefault(p.getIdProducto(), 0.0);
            double probNormalizada = sumaPosterior > 0 ? raw / sumaPosterior : (1.0 / candidatos.size());
            String nombreCat = p.getCategoria() != null ? p.getCategoria().getNombre() : "General";

            resultado.add(new RecomendacionProductoDto(
                    p.getIdProducto(),
                    p.getNombre(),
                    nombreCat,
                    p.getPrecioBase(),
                    p.getStock(),
                    Math.round(probNormalizada * 10000.0) / 10000.0,
                    Math.round(probNormalizada * 10000.0) / 100.0,
                    clima.getEstado().name(),
                    construirMotivo(nombreCat, clima.getEstado())
            ));
        }

        resultado.sort(Comparator.comparingDouble(RecomendacionProductoDto::getProbabilidadBayes).reversed());
        int limiteEfectivo = Math.max(1, Math.min(limit, resultado.size()));

        return Map.of(
                "clima", clima,
                "recomendaciones", resultado.subList(0, limiteEfectivo)
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> previsionInsumosCocina(int dias) {
        int horizonteDias = Math.max(1, Math.min(dias, 14));
        ClimaActualDto clima = openMeteoService.obtenerClimaAbancay();
        List<Producto> productos = productoRepository.findAllWithCategoria();
        List<Pedido> pedidos = pedidoRepository.findAllWithDetalles();

        EstadisticasHistoricas stats = construirEstadisticas(pedidos, Math.max(1, productos.size()));
        List<PrevisionInsumoDto> previsiones = new ArrayList<>();

        for (Producto p : productos) {
            if (!Boolean.TRUE.equals(p.getDisponible())) {
                continue;
            }
            int unidadesHistoricas = stats.conteoPorProducto.getOrDefault(p.getIdProducto(), 0);
            double demandaBaseDiaria = unidadesHistoricas > 0
                    ? Math.max(1.0, unidadesHistoricas / 7.0)
                    : 2.0;

            double factorClimatico = calcularFactorClimatico(p, clima.getEstado(), stats);
            int demandaEstimada = (int) Math.ceil(demandaBaseDiaria * factorClimatico * horizonteDias);
            int stockActual = p.getStock() != null ? p.getStock() : 0;

            String nivelDemanda = factorClimatico >= 1.25
                    ? "ALTA"
                    : (factorClimatico >= 0.95 ? "MEDIA" : "BAJA");

            boolean alertaStockBajo = stockActual < demandaEstimada;
            String nombreCat = p.getCategoria() != null ? p.getCategoria().getNombre() : "General";

            previsiones.add(new PrevisionInsumoDto(
                    p.getIdProducto(),
                    p.getNombre(),
                    nombreCat,
                    stockActual,
                    Math.round(demandaBaseDiaria * 100.0) / 100.0,
                    demandaEstimada,
                    Math.round(factorClimatico * 100.0) / 100.0,
                    nivelDemanda,
                    alertaStockBajo
            ));
        }

        previsiones.sort(Comparator.comparingInt(PrevisionInsumoDto::getDemandaEstimada).reversed());

        return Map.of(
                "clima", clima,
                "horizonteDias", horizonteDias,
                "previsiones", previsiones
        );
    }

    private double calcularScoreBayesiano(Producto producto, EstadoClima estado, EstadisticasHistoricas stats) {
        int countProducto = stats.conteoPorProducto.getOrDefault(producto.getIdProducto(), 0);
        // Prior P(X) con suavizado de Laplace
        double priorP = (countProducto + ALPHA_LAPLACE)
                / (stats.totalUnidades + ALPHA_LAPLACE * Math.max(1, stats.vocabularioProductos));

        Map<EstadoClima, Integer> porClima = stats.coocurrenciasPorProducto
                .getOrDefault(producto.getIdProducto(), new EnumMap<>(EstadoClima.class));

        int coocurrenciaReal = porClima.getOrDefault(estado, 0);
        int pesoAfinidadBase = obtenerPesoAfinidadBase(producto, estado);
        int totalCoocurrencias = countProducto + obtenerSumaAfinidadBase(producto);

        // Verosimilitud P(Clima | X) con suavizado de Laplace (K = 4 estados)
        double likelihood = (coocurrenciaReal + pesoAfinidadBase + ALPHA_LAPLACE)
                / (totalCoocurrencias + ALPHA_LAPLACE * NUM_ESTADOS_CLIMA);

        return priorP * likelihood;
    }

    private double calcularFactorClimatico(Producto producto, EstadoClima estado, EstadisticasHistoricas stats) {
        Map<EstadoClima, Integer> porClima = stats.coocurrenciasPorProducto
                .getOrDefault(producto.getIdProducto(), new EnumMap<>(EstadoClima.class));
        int countProducto = stats.conteoPorProducto.getOrDefault(producto.getIdProducto(), 0);
        int coocurrenciaReal = porClima.getOrDefault(estado, 0);
        int pesoBase = obtenerPesoAfinidadBase(producto, estado);
        int total = countProducto + obtenerSumaAfinidadBase(producto);

        double likelihoodEstado = (coocurrenciaReal + pesoBase + ALPHA_LAPLACE)
                / (total + ALPHA_LAPLACE * NUM_ESTADOS_CLIMA);
        // Relación respecto a distribución uniforme (1 / 4 = 0.25)
        return likelihoodEstado / (1.0 / NUM_ESTADOS_CLIMA);
    }

    private int obtenerPesoAfinidadBase(Producto p, EstadoClima clima) {
        String cat = p.getCategoria() != null && p.getCategoria().getNombre() != null
                ? p.getCategoria().getNombre().toLowerCase(Locale.ROOT)
                : "";

        boolean esCaliente = cat.contains("caf") || cat.contains("waffle") || cat.contains("ndwich");
        boolean esFrio = cat.contains("frapp") || cat.contains("jugo") || cat.contains("ensalada");

        return switch (clima) {
            case FRIO, LLUVIOSO -> esCaliente ? 4 : (esFrio ? 1 : 2);
            case CALUROSO -> esFrio ? 4 : (esCaliente ? 1 : 2);
            case TEMPLADO -> 2;
        };
    }

    private int obtenerSumaAfinidadBase(Producto p) {
        int suma = 0;
        for (EstadoClima c : EstadoClima.values()) {
            suma += obtenerPesoAfinidadBase(p, c);
        }
        return suma;
    }

    private String construirMotivo(String categoria, EstadoClima estado) {
        return switch (estado) {
            case FRIO -> "Alta afinidad bayesiana para clima frío en Abancay (" + categoria + ")";
            case LLUVIOSO -> "Recomendado para tarde lluviosa en Abancay (" + categoria + ")";
            case CALUROSO -> "Alta demanda refrescante con clima caluroso (" + categoria + ")";
            case TEMPLADO -> "Preferencia equilibrada para clima templado (" + categoria + ")";
        };
    }

    private EstadisticasHistoricas construirEstadisticas(List<Pedido> pedidos, int vocabulario) {
        EstadisticasHistoricas stats = new EstadisticasHistoricas(vocabulario);
        if (pedidos == null) {
            return stats;
        }
        for (Pedido pedido : pedidos) {
            if (pedido.getEstado() == EstadoPedido.CANCELADO || pedido.getItems() == null) {
                continue;
            }
            EstadoClima climaInferido = inferirClimaPorHora(pedido);
            for (PedidoItem item : pedido.getItems()) {
                if (item.getProducto() == null) {
                    continue;
                }
                String idProd = item.getProducto().getIdProducto();
                int qty = Math.max(1, item.getCantidad());
                stats.totalUnidades += qty;
                stats.conteoPorProducto.merge(idProd, qty, Integer::sum);

                Map<EstadoClima, Integer> mapaClima = stats.coocurrenciasPorProducto
                        .computeIfAbsent(idProd, k -> new EnumMap<>(EstadoClima.class));
                mapaClima.merge(climaInferido, qty, Integer::sum);
            }
        }
        return stats;
    }

    private EstadoClima inferirClimaPorHora(Pedido pedido) {
        if (pedido.getCreatedAt() == null) {
            return EstadoClima.TEMPLADO;
        }
        int hora = pedido.getCreatedAt().toLocalDateTime().getHour();
        if (hora < 10 || hora >= 19) {
            return EstadoClima.FRIO;
        }
        if (hora >= 12 && hora <= 15) {
            return EstadoClima.CALUROSO;
        }
        return EstadoClima.TEMPLADO;
    }

    private static class EstadisticasHistoricas {
        final int vocabularioProductos;
        int totalUnidades = 0;
        final Map<String, Integer> conteoPorProducto = new HashMap<>();
        final Map<String, Map<EstadoClima, Integer>> coocurrenciasPorProducto = new HashMap<>();

        EstadisticasHistoricas(int vocabularioProductos) {
            this.vocabularioProductos = vocabularioProductos;
        }
    }
}
