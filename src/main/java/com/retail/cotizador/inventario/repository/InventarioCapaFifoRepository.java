package com.retail.cotizador.inventario.repository;

import com.retail.cotizador.inventario.entity.EstadoCapaFifo;
import com.retail.cotizador.inventario.entity.InventarioCapaFifo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventarioCapaFifoRepository extends JpaRepository<InventarioCapaFifo, Long> {

    /**
     * Obtiene las capas activas con saldo disponible en estricto orden FIFO (más antiguas primero).
     */
    @Query("SELECT c FROM InventarioCapaFifo c WHERE " +
           "c.empresaId = :empresaId AND c.sucursalId = :sucursalId AND c.equipoId = :equipoId " +
           "AND c.estado = com.retail.cotizador.inventario.entity.EstadoCapaFifo.ACTIVA " +
           "AND c.cantidadDisponible > 0 " +
           "ORDER BY c.fechaIngreso ASC, c.id ASC")
    List<InventarioCapaFifo> findCapasActivasFifo(
            @Param("empresaId") Long empresaId,
            @Param("sucursalId") Long sucursalId,
            @Param("equipoId") Long equipoId);

    List<InventarioCapaFifo> findByFacturaIdAndEmpresaId(Long facturaId, Long empresaId);

    @Query("SELECT c FROM InventarioCapaFifo c WHERE " +
           "(:empresaId IS NULL OR c.empresaId = :empresaId) AND " +
           "(:sucursalId IS NULL OR c.sucursalId = :sucursalId) AND " +
           "(:equipoId IS NULL OR c.equipoId = :equipoId) AND " +
           "(:estado IS NULL OR c.estado = :estado) " +
           "ORDER BY c.fechaIngreso DESC, c.id DESC")
    Page<InventarioCapaFifo> filtrarCapas(
            @Param("empresaId") Long empresaId,
            @Param("sucursalId") Long sucursalId,
            @Param("equipoId") Long equipoId,
            @Param("estado") EstadoCapaFifo estado,
            Pageable pageable);
}
