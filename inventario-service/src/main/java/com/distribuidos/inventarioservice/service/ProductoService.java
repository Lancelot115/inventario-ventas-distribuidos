package com.distribuidos.inventarioservice.service;

import com.distribuidos.inventarioservice.dto.ProductoRequest;
import com.distribuidos.inventarioservice.dto.ProductoResponse;
import com.distribuidos.inventarioservice.entity.Producto;
import com.distribuidos.inventarioservice.exception.ResourceNotFoundException;
import com.distribuidos.inventarioservice.exception.StockInsuficienteException;
import com.distribuidos.inventarioservice.repository.ProductoRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;

    @Transactional(readOnly = true)
    public List<ProductoResponse> listar() {
        return productoRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtener(Long id) {
        return toResponse(buscarEntidad(id));
    }

    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        Producto producto = Producto.builder()
                .nombre(request.nombre())
                .descripcion(request.descripcion())
                .precioUnitario(request.precioUnitario())
                .stock(request.stock())
                .activo(true)
                .build();

        return toResponse(productoRepository.save(producto));
    }

    @Transactional
    public ProductoResponse actualizar(Long id, ProductoRequest request) {
        Producto producto = buscarEntidad(id);
        producto.setNombre(request.nombre());
        producto.setDescripcion(request.descripcion());
        producto.setPrecioUnitario(request.precioUnitario());
        producto.setStock(request.stock());
        return toResponse(productoRepository.save(producto));
    }

    @Transactional
    public void eliminar(Long id) {
        Producto producto = buscarEntidad(id);
        producto.setActivo(false);
        productoRepository.save(producto);
    }

    @Transactional
    public ProductoResponse descontarStock(Long id, Integer cantidad) {
        Producto producto = buscarEntidad(id);

        if (!Boolean.TRUE.equals(producto.getActivo())) {
            throw new StockInsuficienteException("El producto no se encuentra activo");
        }

        if (producto.getStock() < cantidad) {
            throw new StockInsuficienteException("Stock insuficiente para el producto " + producto.getNombre());
        }

        producto.setStock(producto.getStock() - cantidad);
        return toResponse(productoRepository.save(producto));
    }

    private Producto buscarEntidad(Long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id " + id));
    }

    private ProductoResponse toResponse(Producto producto) {
        return new ProductoResponse(
                producto.getId(),
                producto.getNombre(),
                producto.getDescripcion(),
                producto.getPrecioUnitario(),
                producto.getStock(),
                producto.getActivo()
        );
    }
}
