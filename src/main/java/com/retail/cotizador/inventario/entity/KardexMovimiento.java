package com.retail.cotizador.inventario.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Asiento inmutable del Kardex de Inventario.
 * Cada movimiento está obligatoriamente vinculado a un documento de facturación.
 */
@Entity
@Table(
    name = "kardex_movimientos",
    indexes = {
        @Index(
            name = "idx_kardex_consulta",
            columnList = "empresa_id, sucursal_id, equipo_id, fecha_movimiento"
        ),
        @Index(
            name = "idx_kardex_factura",
            columnList = "empresa_id, factura_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KardexMovimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @Column(name = "equipo_id", nullable = false)
    private Long equipoId;

    @Column(name = "factura_id", nullable = false)
    private Long facturaId;

    @Column(name = "numero_factura", nullable = false, length = 60)
    private String numeroFactura;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_movimiento", nullable = false, length = 35)
    private TipoMovimientoKardex tipoMovimiento;

    @Column(nullable = false)
    private Integer cantidad;

    @Column(name = "costo_unitario_fifo", nullable = false, precision = 12, scale = 4)
    private BigDecimal costoUnitarioFifo;

    @Column(name = "costo_total", nullable = false, precision = 14, scale = 4)
    private BigDecimal costoTotal;

    @Column(name = "saldo_cantidad_resultante", nullable = false)
    private Integer saldoCantidadResultante;

    @Column(name = "valor_saldo_resultante", nullable = false, precision = 14, scale = 4)
    private BigDecimal valorSaldoResultante;

    @Column(name = "seriales_resumen", columnDefinition = "TEXT")
    private String serialesResumen;

    @Column(name = "observaciones", length = 300)
    private String observaciones;

    @Column(name = "usuario_responsable", nullable = false, length = 60)
    private String usuarioResponsable;

    @Column(name = "fecha_movimiento", nullable = false, updatable = false)
    private LocalDateTime fechaMovimiento;

    @PrePersist
    public void prePersist() {
        if (this.fechaMovimiento == null) {
            this.fechaMovimiento = LocalDateTime.now();
        }
    }
}
