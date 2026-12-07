package com.retail.cotizador.inventario.dto;

import com.retail.cotizador.inventario.entity.TipoMovimientoKardex;
import lombok.*;

import java.util.List;

/**
 * Comando interno ejecutado exclusivamente por el Módulo de Facturación
 * al anular una factura o emitir una nota de crédito.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReversionFacturaRequest {
    private Long empresaId;
    private Long sucursalId;
    private Long equipoId;
    private Long facturaOrigenId;
    private Long facturaDocumentoReversionId;
    private String numeroDocumentoReversion;
    private TipoMovimientoKardex tipoMovimiento; // REVERSION_ANULACION o DEVOLUCION_NOTA_CREDITO
    private Integer cantidad;
    private List<String> numeroSeries;
    private String usuarioResponsable;
    private String observaciones;
}
