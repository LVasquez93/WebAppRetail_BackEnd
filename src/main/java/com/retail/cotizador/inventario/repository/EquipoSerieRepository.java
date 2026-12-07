package com.retail.cotizador.inventario.repository;

import com.retail.cotizador.inventario.entity.EquipoSerie;
import com.retail.cotizador.inventario.entity.EstadoSerie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EquipoSerieRepository extends JpaRepository<EquipoSerie, Long> {

    boolean existsByEmpresaIdAndNumeroSerie(Long empresaId, String numeroSerie);

    Optional<EquipoSerie> findByEmpresaIdAndNumeroSerie(Long empresaId, String numeroSerie);

    List<EquipoSerie> findByEmpresaIdAndNumeroSerieIn(Long empresaId, List<String> numeroSeries);

    List<EquipoSerie> findByFacturaVentaIdAndEmpresaId(Long facturaVentaId, Long empresaId);

    List<EquipoSerie> findByFacturaCompraIdAndEmpresaId(Long facturaCompraId, Long empresaId);

    @Query("SELECT s FROM EquipoSerie s " +
           "JOIN com.retail.cotizador.equipos.entity.Equipo e ON e.id = s.equipoId " +
           "WHERE (:empresaId IS NULL OR s.empresaId = :empresaId) AND " +
           "(:sucursalId IS NULL OR s.sucursalActualId = :sucursalId) AND " +
           "(:equipoId IS NULL OR s.equipoId = :equipoId) AND " +
           "(:estado IS NULL OR s.estado = :estado) AND " +
           "(:q IS NULL OR :q = '' OR " +
           "LOWER(s.numeroSerie) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(e.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(COALESCE(e.partNumber, '')) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "ORDER BY s.fechaUltimoMovimiento DESC, s.id DESC")
    Page<EquipoSerie> filtrarSeries(
            @Param("empresaId") Long empresaId,
            @Param("sucursalId") Long sucursalId,
            @Param("equipoId") Long equipoId,
            @Param("estado") EstadoSerie estado,
            @Param("q") String q,
            Pageable pageable);
}
