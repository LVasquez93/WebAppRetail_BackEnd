package com.retail.cotizador.facturacion.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos oficiales de Documento Tributario Electrónico (DTE) del Ministerio de Hacienda de El Salvador,
 * más documento interno de registro de compra a proveedor.
 */
@Getter
@RequiredArgsConstructor
public enum TipoDte {
    FACTURA_01("01", "Factura Consumidor Final"),
    CCF_03("03", "Comprobante de Crédito Fiscal"),
    NOTA_CREDITO_05("05", "Nota de Crédito"),
    COMPRA_INTERNA("COMPRA", "Factura de Compra (Proveedor)");

    private final String codigoMh;
    private final String descripcion;
}
