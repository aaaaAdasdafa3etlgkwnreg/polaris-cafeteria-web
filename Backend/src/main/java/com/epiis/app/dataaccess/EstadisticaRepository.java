package com.epiis.app.dataaccess;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.epiis.app.dto.ProductoEstrellaDTO;
import com.epiis.app.dto.VentaSemanaDTO;
import com.epiis.app.entity.Pedido;

public interface EstadisticaRepository extends JpaRepository<Pedido, String> {

    // Total vendido HOY (MySQL 8)
    @Query(value = """
        SELECT COALESCE(SUM(p.totalPagar), 0)
        FROM pedido p
        WHERE DATE(p.createdAt) = CURDATE()
          AND p.estado <> 'CANCELADO'
    """, nativeQuery = true)
    Double totalVendidoHoy();

    // Ventas últimos 7 días (MySQL 8)
    @Query(value = """
        SELECT
          DATE(p.createdAt) AS dia,
          COALESCE(SUM(p.totalPagar), 0) AS total
        FROM pedido p
        WHERE p.createdAt >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
          AND p.estado <> 'CANCELADO'
        GROUP BY DATE(p.createdAt)
        ORDER BY DATE(p.createdAt)
    """, nativeQuery = true)
    List<VentaSemanaDTO> ventasSemana();

    // Producto estrella por rango de fechas (MySQL 8)
    @Query(value = """
        SELECT
          pr.nombre AS nombre,
          CAST(COALESCE(SUM(pi.cantidad), 0) AS SIGNED) AS totalVendido
        FROM pedidoItem pi
        JOIN producto pr ON pr.idProducto = pi.idProducto
        JOIN pedido p ON p.idPedido = pi.idPedido
        WHERE p.createdAt >= STR_TO_DATE(:inicio, '%Y-%m-%d')
          AND p.createdAt < DATE_ADD(STR_TO_DATE(:fin, '%Y-%m-%d'), INTERVAL 1 DAY)
          AND p.estado <> 'CANCELADO'
        GROUP BY pr.nombre
        ORDER BY totalVendido DESC
    """, nativeQuery = true)
    List<ProductoEstrellaDTO> productoEstrella(
        @Param("inicio") String inicio,
        @Param("fin") String fin
    );
}
