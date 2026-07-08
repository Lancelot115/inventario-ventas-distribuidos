package com.distribuidos.ventasservice.client;

import com.distribuidos.ventasservice.dto.ProductoInventarioResponse;
import com.distribuidos.ventasservice.dto.StockDescuentoRequest;
import com.distribuidos.ventasservice.exception.InventarioNoDisponibleException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
@RequiredArgsConstructor
public class InventarioClient {

    private final RestTemplate restTemplate;

    @Value("${inventario.service.url}")
    private String inventarioServiceUrl;

    public ProductoInventarioResponse obtenerProducto(Long productoId) {
        try {
            return restTemplate.getForObject(
                    inventarioServiceUrl + "/api/productos/" + productoId,
                    ProductoInventarioResponse.class
            );
        } catch (HttpStatusCodeException ex) {
            throw new InventarioNoDisponibleException("Inventario respondio con error: " + ex.getResponseBodyAsString());
        } catch (RestClientException ex) {
            throw new InventarioNoDisponibleException("Servicio de inventario no disponible");
        }
    }

    public ProductoInventarioResponse descontarStock(Long productoId, Integer cantidad) {
        try {
            HttpEntity<StockDescuentoRequest> entity = new HttpEntity<>(new StockDescuentoRequest(cantidad));
            return restTemplate.exchange(
                    inventarioServiceUrl + "/api/productos/" + productoId + "/descontar-stock",
                    HttpMethod.PUT,
                    entity,
                    ProductoInventarioResponse.class
            ).getBody();
        } catch (HttpStatusCodeException ex) {
            throw new InventarioNoDisponibleException("No se pudo descontar stock: " + ex.getResponseBodyAsString());
        } catch (RestClientException ex) {
            throw new InventarioNoDisponibleException("Servicio de inventario no disponible. La venta no fue registrada");
        }
    }
}
