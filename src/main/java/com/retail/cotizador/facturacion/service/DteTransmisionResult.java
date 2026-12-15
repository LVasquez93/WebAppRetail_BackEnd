package com.retail.cotizador.facturacion.service;

import com.retail.cotizador.facturacion.entity.EstadoDte;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DteTransmisionResult {
    private EstadoDte estadoResultante;
    private String selloRecibido;
    private String codigoRespuestaMh;
    private String mensaje;
    private String jsonDteFirmado;
    private String respuestaRawJson;
}
