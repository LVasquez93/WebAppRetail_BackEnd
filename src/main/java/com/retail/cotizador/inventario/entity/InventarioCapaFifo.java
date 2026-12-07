package com.retail.cotizador.inventario.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Capa o lote de entrada al inventario bajo método PEPS/FIFO.
 * Solo se origina a partir de un documento de facturación (compra) y se consume en orden cronológico.
 */
@Entity
@Table(
    name = "inventario_capas_fifo",
    indexes = {
        @Index(
            name = "idx_capa_fifo_consulta",
            columnList = "empresa_id, sucursal_id, equipo_id, estado, fecha_ingreso"
        ),
        @Index(
            name = "idx_capa_fifo_factura",
            columnList = "empresa_id, factura_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioCapaFifo {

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

    @Column(name = "numero_documento", nullable = false, length = 60)
    private String numeroDocumento;

    @Column(name = "fecha_ingreso", nullable = false)
    private LocalDateTime fechaIngreso;

    @Column(name = "cantidad_inicial", nullable = false)
    private Integer cantidadInicial;

    @Column(name = "cantidad_disponible", nullable = false)
    private Integer cantidadDisponible;

    @Column(name = "costo_unitario", nullable = false, precision = 12, scale = 4)
    private BigDecimal costoUnitario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EstadoCapaFifo estado = EstadoCapaFifo.ACTIVA;

    @Column(name = "usuario_registro", nullable = false, length = 60)
    private String usuarioRegistro;

    @Version
    private Long version;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.fechaCreacion == null) {
            this.fechaCreacion = now;
        }
        if (this.fechaIngreso == null) {
            this.fechaIngreso = now;
        }
        if (this.estado == null) {
            this.estado = EstadoCapaFifo.ACTIVA;
        }
    }
}
