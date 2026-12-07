package com.retail.cotizador.inventario.entity;

/**
 * Tipos de movimiento en el Kardex inmutable.
 * Todas las alteraciones comerciales provienen exclusivamente del Módulo de Facturación.
 */
public enum TipoMovimientoKardex {
    ENTRADA_FACTURA_COMPRA,
    SALIDA_FACTURA_VENTA,
    REVERSION_ANULACION,
    DEVOLUCION_NOTA_CREDITO
}
