package com.retail.cotizador.facturacion.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ItemFacturaRequestDto {
    private Long equipoId;
    private String descripcion;
    private Integer cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal descuento;
    private String tipoVenta; // GRAVADA (default), EXENTA, NO_SUJETA
    private List<String> numeroSeries;
}
