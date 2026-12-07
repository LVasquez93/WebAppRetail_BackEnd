package com.retail.cotizador.inventario.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Trazabilidad unitaria por número de serie de equipos en inventario.
 * Unicidad garantizada por empresa (multi-tenant).
 */
@Entity
@Table(
    name = "equipo_series",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_serie_empresa",
            columnNames = {"empresa_id", "numero_serie"}
        )
    },
    indexes = {
        @Index(
            name = "idx_serie_consulta",
            columnList = "empresa_id, sucursal_actual_id, equipo_id, estado"
        ),
        @Index(
            name = "idx_serie_factura_venta",
            columnList = "empresa_id, factura_venta_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EquipoSerie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "sucursal_actual_id", nullable = false)
    private Long sucursalActualId;

    @Column(name = "equipo_id", nullable = false)
    private Long equipoId;

    @Column(name = "capa_fifo_id", nullable = false)
    private Long capaFifoId;

    @Column(name = "numero_serie", nullable = false, length = 120)
    private String numeroSerie;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EstadoSerie estado = EstadoSerie.DISPONIBLE;

    @Column(name = "factura_compra_id", nullable = false)
    private Long facturaCompraId;

    @Column(name = "factura_venta_id")
    private Long facturaVentaId;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "fecha_ingreso", nullable = false, updatable = false)
    private LocalDateTime fechaIngreso;

    @Column(name = "fecha_ultimo_movimiento", nullable = false)
    private LocalDateTime fechaUltimoMovimiento;

    @Version
    private Long version;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.fechaIngreso == null) {
            this.fechaIngreso = now;
        }
        if (this.fechaUltimoMovimiento == null) {
            this.fechaUltimoMovimiento = now;
        }
        if (this.estado == null) {
            this.estado = EstadoSerie.DISPONIBLE;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.fechaUltimoMovimiento = LocalDateTime.now();
    }
}
