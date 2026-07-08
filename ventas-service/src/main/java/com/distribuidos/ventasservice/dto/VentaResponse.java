package com.distribuidos.ventasservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VentaResponse(
        Long id,
        Long productoId,
        String nombreProducto,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal total,
        String estado,
        LocalDateTime fechaRegistro
) {
}
