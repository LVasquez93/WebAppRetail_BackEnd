package com.retail.cotizador.inventario.dto;

import com.retail.cotizador.inventario.entity.EstadoCapaFifo;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioCapaFifoDto {
    private Long id;
    private Long empresaId;
    private Long sucursalId;
    private String sucursalNombre;
    private Long equipoId;
    private String equipoDescripcion;
    private String equipoPartNumber;
    private Long facturaId;
    private String numeroDocumento;
    private LocalDateTime fechaIngreso;
    private Integer cantidadInicial;
    private Integer cantidadDisponible;
    private BigDecimal costoUnitario;
    private EstadoCapaFifo estado;
    private String usuarioRegistro;
}
