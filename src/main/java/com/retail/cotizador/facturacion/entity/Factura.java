package com.retail.cotizador.facturacion.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Documento de Facturación Electrónica (DTE) o Factura de Compra.
 * Único documento autorizado para disparar movimientos en el Inventario FIFO y Kardex.
 */
@Entity
@Table(
    name = "facturas",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_factura_codigo_gen", columnNames = {"codigo_generacion"}),
        @UniqueConstraint(name = "uk_factura_numero_control", columnNames = {"empresa_id", "numero_control"})
    },
    indexes = {
        @Index(name = "idx_factura_consulta", columnList = "empresa_id, sucursal_id, fecha_emision, estado_dte"),
        @Index(name = "idx_factura_cliente", columnList = "empresa_id, cliente_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Factura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "cotizacion_origen_id")
    private Long cotizacionOrigenId;

    @Column(name = "factura_relacionada_id")
    private Long facturaRelacionadaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_operacion", nullable = false, length = 20)
    private TipoOperacionFacturacion tipoOperacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_dte", nullable = false, length = 25)
    private TipoDte tipoDte;

    @Column(name = "codigo_generacion", nullable = false, length = 36)
    private String codigoGeneracion;

    @Column(name = "numero_control", nullable = false, length = 40)
    private String numeroControl;

    @Column(name = "sello_recibido", length = 80)
    private String selloRecibido;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_dte", nullable = false, length = 25)
    @Builder.Default
    private EstadoDte estadoDte = EstadoDte.BORRADOR;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "hora_emision", nullable = false)
    private LocalTime horaEmision;

    @Column(name = "condicion_operacion", nullable = false)
    @Builder.Default
    private Integer condicionOperacion = 1; // 1 = Contado, 2 = Crédito, 3 = Otro

    @Column(name = "receptor_nombre", nullable = false, length = 200)
    private String receptorNombre;

    @Column(name = "receptor_nit_dui", length = 20)
    private String receptorNitDui;

    @Column(name = "receptor_nrc", length = 20)
    private String receptorNrc;

    @Column(name = "receptor_correo", length = 120)
    private String receptorCorreo;

    @Column(name = "total_gravada", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalGravada = BigDecimal.ZERO;

    @Column(name = "total_exenta", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalExenta = BigDecimal.ZERO;

    @Column(name = "total_no_sujeta", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalNoSujeta = BigDecimal.ZERO;

    @Column(name = "monto_iva", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal montoIva = BigDecimal.ZERO;

    @Column(name = "iva_retenido", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal ivaRetenido = BigDecimal.ZERO;

    @Column(name = "iva_percibido", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal ivaPercibido = BigDecimal.ZERO;

    @Column(name = "total_pagar", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalPagar = BigDecimal.ZERO;

    @Column(name = "total_en_letras", nullable = false, length = 255)
    private String totalEnLetras;

    @Lob
    @Column(name = "json_dte_firmado", columnDefinition = "LONGTEXT")
    private String jsonDteFirmado;

    @Column(name = "observaciones", length = 400)
    private String observaciones;

    @Column(name = "usuario_emisor", nullable = false, length = 60)
    private String usuarioEmisor;

    @OneToMany(mappedBy = "factura", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ItemFactura> items = new ArrayList<>();

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Version
    private Long version;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.fechaCreacion == null) this.fechaCreacion = now;
        if (this.fechaEmision == null) this.fechaEmision = now.toLocalDate();
        if (this.horaEmision == null) this.horaEmision = now.toLocalTime();
        if (this.estadoDte == null) this.estadoDte = EstadoDte.BORRADOR;
        if (this.condicionOperacion == null) this.condicionOperacion = 1;
    }

    public void addItem(ItemFactura item) {
        items.add(item);
        item.setFactura(this);
    }
}
