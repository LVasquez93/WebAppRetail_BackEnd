package com.retail.cotizador.inventario.repository;

import com.retail.cotizador.inventario.entity.InventarioStock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InventarioStockRepository extends JpaRepository<InventarioStock, Long> {

    Optional<InventarioStock> findByEmpresaIdAndSucursalIdAndEquipoId(
            Long empresaId,
            Long sucursalId,
            Long equipoId);

    @Query("SELECT s FROM InventarioStock s " +
           "JOIN com.retail.cotizador.equipos.entity.Equipo e ON e.id = s.equipoId " +
           "WHERE (:empresaId IS NULL OR s.empresaId = :empresaId) AND " +
           "(:sucursalId IS NULL OR s.sucursalId = :sucursalId) AND " +
           "(:soloBajoMinimo = false OR s.cantidadDisponible <= s.stockMinimo) AND " +
           "(:q IS NULL OR :q = '' OR " +
           "LOWER(e.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(COALESCE(e.partNumber, '')) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "ORDER BY s.fechaActualizacion DESC, s.id DESC")
    Page<InventarioStock> filtrarStock(
            @Param("empresaId") Long empresaId,
            @Param("sucursalId") Long sucursalId,
            @Param("soloBajoMinimo") boolean soloBajoMinimo,
            @Param("q") String q,
            Pageable pageable);
}
