package com.retail.cotizador.facturacion.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FacturaCompraRequestDto {
    private Long empresaId;
    private Long sucursalId;
    private String proveedorNombre;
    private String proveedorNit;
    private String numeroFacturaProveedor;
    private String observaciones;
    private List<ItemCompraRequestDto> items;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ItemCompraRequestDto {
        private Long equipoId;
        private Integer cantidad;
        private BigDecimal costoUnitario;
        private List<String> numeroSeries;
    }
}
