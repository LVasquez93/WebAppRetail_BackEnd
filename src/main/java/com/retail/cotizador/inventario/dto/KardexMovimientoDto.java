package com.retail.cotizador.inventario.dto;

import com.retail.cotizador.inventario.entity.TipoMovimientoKardex;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KardexMovimientoDto {
    private Long id;
    private Long empresaId;
    private Long sucursalId;
    private String sucursalNombre;
    private Long equipoId;
    private String equipoDescripcion;
    private String equipoPartNumber;
    private Long facturaId;
    private String numeroFactura;
    private TipoMovimientoKardex tipoMovimiento;
    private Integer cantidad;
    private BigDecimal costoUnitarioFifo;
    private BigDecimal costoTotal;
    private Integer saldoCantidadResultante;
    private BigDecimal valorSaldoResultante;
    private String serialesResumen;
    private String observaciones;
    private String usuarioResponsable;
    private LocalDateTime fechaMovimiento;
}
