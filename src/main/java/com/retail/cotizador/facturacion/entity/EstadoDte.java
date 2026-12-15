package com.retail.cotizador.facturacion.entity;

/**
 * Ciclo de vida fiscal de un Documento Tributario Electrónico (DTE).
 */
public enum EstadoDte {
    BORRADOR,
    FIRMADO,
    TRANSMITIDO_MH,
    CONTINGENCIA,
    INVALIDADO,
    RECHAZADO
}
