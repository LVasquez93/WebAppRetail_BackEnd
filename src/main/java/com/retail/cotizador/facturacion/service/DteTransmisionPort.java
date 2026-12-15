package com.retail.cotizador.facturacion.service;

import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.facturacion.entity.Factura;
import com.retail.cotizador.sucursales.entity.Sucursal;

/**
 * Puerto desacoplado para firma electrónica JWS y transmisión en línea al Ministerio de Hacienda.
 */
public interface DteTransmisionPort {

    DteTransmisionResult transmitirDte(Factura factura, Empresa empresa, Sucursal sucursal);

    DteTransmisionResult invalidarDte(Factura factura, Empresa empresa, Sucursal sucursal, String motivo);
}
