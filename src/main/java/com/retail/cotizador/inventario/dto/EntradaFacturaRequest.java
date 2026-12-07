package com.retail.cotizador.inventario.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Comando interno ejecutado exclusivamente por el Módulo de Facturación
 * al registrar una factura de compra.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntradaFacturaRequest {
    private Long empresaId;
    private Long sucursalId;
    private Long equipoId;
    private Long facturaId;
    private String numeroFactura;
    private Integer cantidad;
    private BigDecimal costoUnitario;
    private LocalDateTime fechaIngreso;
    private List<String> numeroSeries;
    private String usuarioResponsable;
    private String observaciones;
}
