package com.retail.cotizador.inventario.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioStockDto {
    private Long id;
    private Long empresaId;
    private Long sucursalId;
    private String sucursalNombre;
    private Long equipoId;
    private String equipoDescripcion;
    private String equipoPartNumber;
    private Boolean requiereSerie;
    private Integer cantidadDisponible;
    private BigDecimal valorTotalFifo;
    private BigDecimal costoPromedioFifo;
    private Integer stockMinimo;
    private boolean bajoMinimo;
    private LocalDateTime fechaActualizacion;
}
