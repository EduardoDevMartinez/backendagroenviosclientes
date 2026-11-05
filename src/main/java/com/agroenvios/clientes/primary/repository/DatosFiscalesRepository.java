package com.agroenvios.clientes.primary.repository;

import com.agroenvios.clientes.primary.model.DatosFiscales;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DatosFiscalesRepository extends JpaRepository<DatosFiscales, Long> {

    Optional<DatosFiscales> findByUserId(Long userId);
}
