package com.distribuidos.ventasservice.dto;

import java.math.BigDecimal;

public record ProductoInventarioResponse(
        Long id,
        String nombre,
        String descripcion,
        BigDecimal precioUnitario,
        Integer stock,
        Boolean activo
) {
}
