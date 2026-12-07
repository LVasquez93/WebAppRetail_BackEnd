package com.retail.cotizador.inventario.repository;

import com.retail.cotizador.inventario.entity.KardexMovimiento;
import com.retail.cotizador.inventario.entity.TipoMovimientoKardex;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface KardexMovimientoRepository extends JpaRepository<KardexMovimiento, Long> {

    List<KardexMovimiento> findByFacturaIdAndEmpresaIdOrderByIdAsc(Long facturaId, Long empresaId);

    @Query("SELECT k FROM KardexMovimiento k " +
           "JOIN com.retail.cotizador.equipos.entity.Equipo e ON e.id = k.equipoId " +
           "WHERE (:empresaId IS NULL OR k.empresaId = :empresaId) AND " +
           "(:sucursalId IS NULL OR k.sucursalId = :sucursalId) AND " +
           "(:equipoId IS NULL OR k.equipoId = :equipoId) AND " +
           "(:tipo IS NULL OR k.tipoMovimiento = :tipo) AND " +
           "(:desde IS NULL OR k.fechaMovimiento >= :desde) AND " +
           "(:hasta IS NULL OR k.fechaMovimiento <= :hasta) AND " +
           "(:q IS NULL OR :q = '' OR " +
           "LOWER(k.numeroFactura) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(COALESCE(k.serialesResumen, '')) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(e.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(COALESCE(e.partNumber, '')) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "ORDER BY k.fechaMovimiento DESC, k.id DESC")
    Page<KardexMovimiento> filtrarKardex(
            @Param("empresaId") Long empresaId,
            @Param("sucursalId") Long sucursalId,
            @Param("equipoId") Long equipoId,
            @Param("tipo") TipoMovimientoKardex tipo,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("q") String q,
            Pageable pageable);

    @Query("SELECT k FROM KardexMovimiento k WHERE " +
           "k.empresaId = :empresaId AND " +
           "k.serialesResumen LIKE CONCAT('%', :numeroSerie, '%') " +
           "ORDER BY k.fechaMovimiento ASC, k.id ASC")
    List<KardexMovimiento> findHistorialPorSerie(
            @Param("empresaId") Long empresaId,
            @Param("numeroSerie") String numeroSerie);
}
