package com.distribuidos.inventarioservice.repository;

import com.distribuidos.inventarioservice.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
}
