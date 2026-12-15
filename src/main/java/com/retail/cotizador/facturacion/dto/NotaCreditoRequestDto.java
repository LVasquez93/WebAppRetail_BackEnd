package com.retail.cotizador.facturacion.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotaCreditoRequestDto {
    private String observaciones;
    private List<ItemFacturaRequestDto> items;
}
