package com.retail.cotizador.inventario.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Resumen consolidado de existencias y valorización FIFO por equipo y sucursal.
 * Se actualiza atómicamente dentro de la misma transacción de los movimientos disparados por Facturación.
 */
@Entity
@Table(
    name = "inventario_stock",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_stock_tenant_equipo",
            columnNames = {"empresa_id", "sucursal_id", "equipo_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_stock_empresa_sucursal",
            columnList = "empresa_id, sucursal_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @Column(name = "equipo_id", nullable = false)
    private Long equipoId;

    @Column(name = "cantidad_disponible", nullable = false)
    @Builder.Default
    private Integer cantidadDisponible = 0;

    @Column(name = "valor_total_fifo", nullable = false, precision = 14, scale = 4)
    @Builder.Default
    private BigDecimal valorTotalFifo = BigDecimal.ZERO;

    @Column(name = "stock_minimo", nullable = false)
    @Builder.Default
    private Integer stockMinimo = 0;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    @Version
    private Long version;

    @PrePersist
    @PreUpdate
    public void prePersistOrUpdate() {
        this.fechaActualizacion = LocalDateTime.now();
        if (this.cantidadDisponible == null) {
            this.cantidadDisponible = 0;
        }
        if (this.valorTotalFifo == null) {
            this.valorTotalFifo = BigDecimal.ZERO;
        }
        if (this.stockMinimo == null) {
            this.stockMinimo = 0;
        }
    }
}
