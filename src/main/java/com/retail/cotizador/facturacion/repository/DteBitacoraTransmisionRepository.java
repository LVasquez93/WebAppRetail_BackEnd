package com.retail.cotizador.facturacion.repository;

import com.retail.cotizador.facturacion.entity.DteBitacoraTransmision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DteBitacoraTransmisionRepository extends JpaRepository<DteBitacoraTransmision, Long> {
    List<DteBitacoraTransmision> findByFacturaIdOrderByFechaEventoDesc(Long facturaId);
}
