package com.retail.cotizador.facturacion.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Línea de detalle de un DTE / Factura.
 */
@Entity
@Table(name = "factura_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ItemFactura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "factura_id", nullable = false)
    private Factura factura;

    @Column(name = "equipo_id", nullable = false)
    private Long equipoId;

    @Column(name = "numero_item", nullable = false)
    private Integer numeroItem;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "part_number", length = 100)
    private String partNumber;

    @Column(nullable = false)
    private Integer cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 4)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal descuento = BigDecimal.ZERO;

    @Column(name = "venta_gravada", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal ventaGravada = BigDecimal.ZERO;

    @Column(name = "venta_exenta", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal ventaExenta = BigDecimal.ZERO;

    @Column(name = "venta_no_sujeta", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal ventaNoSujeta = BigDecimal.ZERO;

    @Column(name = "seriales_asignados", columnDefinition = "TEXT")
    private String serialesAsignados;
}
