package com.retail.cotizador.facturacion.repository;

import com.retail.cotizador.facturacion.entity.EstadoDte;
import com.retail.cotizador.facturacion.entity.Factura;
import com.retail.cotizador.facturacion.entity.TipoDte;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface FacturaRepository extends JpaRepository<Factura, Long> {

    @Query("SELECT DISTINCT f FROM Factura f LEFT JOIN FETCH f.items WHERE f.id = :id")
    Optional<Factura> findByIdWithItems(@Param("id") Long id);

    Optional<Factura> findByCodigoGeneracion(String codigoGeneracion);

    long countByEmpresaIdAndNumeroControlStartingWith(Long empresaId, String prefix);

    @Query("SELECT f FROM Factura f WHERE " +
           "(:empresaId IS NULL OR f.empresaId = :empresaId) AND " +
           "(:sucursalId IS NULL OR f.sucursalId = :sucursalId) AND " +
           "(:tipoDte IS NULL OR f.tipoDte = :tipoDte) AND " +
           "(:estadoDte IS NULL OR f.estadoDte = :estadoDte) AND " +
           "(:desde IS NULL OR f.fechaEmision >= :desde) AND " +
           "(:hasta IS NULL OR f.fechaEmision <= :hasta) AND " +
           "(:q IS NULL OR :q = '' OR " +
           "LOWER(f.numeroControl) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(f.codigoGeneracion) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(f.receptorNombre) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
           "LOWER(COALESCE(f.receptorNrc, '')) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "ORDER BY f.fechaCreacion DESC, f.id DESC")
    Page<Factura> filtrarFacturas(
            @Param("empresaId") Long empresaId,
            @Param("sucursalId") Long sucursalId,
            @Param("tipoDte") TipoDte tipoDte,
            @Param("estadoDte") EstadoDte estadoDte,
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta,
            @Param("q") String q,
            Pageable pageable);
}
