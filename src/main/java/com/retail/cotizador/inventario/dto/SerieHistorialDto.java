package com.retail.cotizador.inventario.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SerieHistorialDto {
    private EquipoSerieDto serie;
    private List<KardexMovimientoDto> movimientos;
}
