package com.distribuidos.ventasservice.service;

import com.distribuidos.ventasservice.client.InventarioClient;
import com.distribuidos.ventasservice.dto.ProductoInventarioResponse;
import com.distribuidos.ventasservice.dto.VentaRequest;
import com.distribuidos.ventasservice.dto.VentaResponse;
import com.distribuidos.ventasservice.entity.Venta;
import com.distribuidos.ventasservice.exception.ResourceNotFoundException;
import com.distribuidos.ventasservice.repository.VentaRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VentaService {

    private final VentaRepository ventaRepository;
    private final InventarioClient inventarioClient;

    @Transactional(readOnly = true)
    public List<VentaResponse> listar() {
        return ventaRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaResponse obtener(Long id) {
        return toResponse(buscarEntidad(id));
    }

    @Transactional
    public VentaResponse registrar(VentaRequest request) {
        ProductoInventarioResponse producto = inventarioClient.obtenerProducto(request.productoId());
        ProductoInventarioResponse productoActualizado = inventarioClient.descontarStock(
                request.productoId(),
                request.cantidad()
        );

        BigDecimal total = producto.precioUnitario().multiply(BigDecimal.valueOf(request.cantidad()));

        Venta venta = Venta.builder()
                .productoId(producto.id())
                .nombreProducto(productoActualizado.nombre())
                .cantidad(request.cantidad())
                .precioUnitario(producto.precioUnitario())
                .total(total)
                .estado("REGISTRADA")
                .fechaRegistro(LocalDateTime.now())
                .build();

        return toResponse(ventaRepository.save(venta));
    }

    @Transactional
    public void eliminar(Long id) {
        Venta venta = buscarEntidad(id);
        ventaRepository.delete(venta);
    }

    private Venta buscarEntidad(Long id) {
        return ventaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta no encontrada con id " + id));
    }

    private VentaResponse toResponse(Venta venta) {
        return new VentaResponse(
                venta.getId(),
                venta.getProductoId(),
                venta.getNombreProducto(),
                venta.getCantidad(),
                venta.getPrecioUnitario(),
                venta.getTotal(),
                venta.getEstado(),
                venta.getFechaRegistro()
        );
    }
}
