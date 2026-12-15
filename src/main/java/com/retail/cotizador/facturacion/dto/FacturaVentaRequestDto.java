package com.retail.cotizador.facturacion.dto;

import com.retail.cotizador.facturacion.entity.TipoDte;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FacturaVentaRequestDto {
    private Long empresaId;
    private Long sucursalId;
    private Long clienteId;
    private Long cotizacionOrigenId;
    private TipoDte tipoDte; // FACTURA_01 o CCF_03
    private Integer condicionOperacion; // 1 = Contado, 2 = Crédito
    private boolean aplicarRetencion1Porciento;
    private String receptorNombre;
    private String receptorNitDui;
    private String receptorNrc;
    private String receptorCorreo;
    private String observaciones;
    private List<ItemFacturaRequestDto> items;
}
