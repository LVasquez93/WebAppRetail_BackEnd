package com.retail.cotizador.inventario.dto;

import lombok.*;

import java.util.List;

/**
 * Comando interno ejecutado exclusivamente por el Módulo de Facturación
 * al emitir una factura de venta.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalidaFacturaRequest {
    private Long empresaId;
    private Long sucursalId;
    private Long equipoId;
    private Long facturaId;
    private String numeroFactura;
    private Long clienteId;
    private Integer cantidad;
    private List<String> numeroSeries;
    private String usuarioResponsable;
    private String observaciones;
}
