package com.retail.cotizador.inventario.dto;

import com.retail.cotizador.inventario.entity.EstadoSerie;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EquipoSerieDto {
    private Long id;
    private Long empresaId;
    private Long sucursalActualId;
    private String sucursalNombre;
    private Long equipoId;
    private String equipoDescripcion;
    private String equipoPartNumber;
    private Long capaFifoId;
    private String numeroSerie;
    private EstadoSerie estado;
    private Long facturaCompraId;
    private Long facturaVentaId;
    private Long clienteId;
    private LocalDateTime fechaIngreso;
    private LocalDateTime fechaUltimoMovimiento;
}
