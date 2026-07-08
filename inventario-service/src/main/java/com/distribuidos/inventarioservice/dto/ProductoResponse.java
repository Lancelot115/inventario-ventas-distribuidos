package com.distribuidos.inventarioservice.dto;

import java.math.BigDecimal;

public record ProductoResponse(
        Long id,
        String nombre,
        String descripcion,
        BigDecimal precioUnitario,
        Integer stock,
        Boolean activo
) {
}
