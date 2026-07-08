package com.distribuidos.ventasservice.repository;

import com.distribuidos.ventasservice.entity.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VentaRepository extends JpaRepository<Venta, Long> {
}
