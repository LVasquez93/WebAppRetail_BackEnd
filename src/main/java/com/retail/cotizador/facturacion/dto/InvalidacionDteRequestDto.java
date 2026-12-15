package com.retail.cotizador.facturacion.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvalidacionDteRequestDto {
    private String motivoInvalidacion;
}
