package com.retail.cotizador.facturacion.service;

import com.retail.cotizador.common.util.NumeroALetrasUtil;
import com.retail.cotizador.facturacion.entity.Factura;
import com.retail.cotizador.facturacion.entity.ItemFactura;
import com.retail.cotizador.facturacion.entity.TipoDte;
import com.retail.cotizador.facturacion.repository.FacturaRepository;
import com.retail.cotizador.sucursales.entity.Sucursal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Motor de cálculo tributario y generación de identificadores oficiales DTE (El Salvador):
 * - Código de Generación (UUID v4 en mayúsculas)
 * - Número de Control DTE-XX-YYYYYYYY-ZZZZZZZZZZZZZZZ
 * - Validación fiscal para CCF (DTE-03) y cálculo de IVA / retenciones / total en letras.
 */
@Service
@RequiredArgsConstructor
public class FacturacionCalculoService {

    private final FacturaRepository facturaRepository;

    public String generarCodigoGeneracion() {
        return UUID.randomUUID().toString().toUpperCase();
    }

    /**
     * Genera el Número de Control DTE oficial:
     * Formato MH: DTE-{tipo2}-{codEstable4}{codPuntoVenta4}-{correlativo15}
     * Para compras internas: COMPRA-{codEstable4}-{correlativo8}
     */
    public String generarNumeroControl(Long empresaId, Sucursal sucursal, TipoDte tipoDte) {
        String estable = normalizarCodigo4(sucursal.getCodEstableMh(), "M001");
        String punto = normalizarCodigo4(sucursal.getCodPuntoVentaMh(), "P001");

        if (tipoDte == TipoDte.COMPRA_INTERNA) {
            String prefix = "COMPRA-" + estable + "-";
            long siguiente = facturaRepository.countByEmpresaIdAndNumeroControlStartingWith(empresaId, prefix) + 1;
            return prefix + String.format("%08d", siguiente);
        }

        String prefix = "DTE-" + tipoDte.getCodigoMh() + "-" + estable + punto + "-";
        long siguiente = facturaRepository.countByEmpresaIdAndNumeroControlStartingWith(empresaId, prefix) + 1;
        return prefix + String.format("%015d", siguiente);
    }

    /**
     * Valida requisitos fiscales obligatorios según tipo de DTE.
     */
    public void validarRequisitosFiscales(Factura factura) {
        if (factura.getTipoDte() == TipoDte.CCF_03) {
            if (factura.getReceptorNrc() == null || factura.getReceptorNrc().isBlank()) {
                throw new IllegalArgumentException("El Comprobante de Crédito Fiscal (DTE-03) exige el NRC del receptor.");
            }
            if (factura.getReceptorNitDui() == null || factura.getReceptorNitDui().isBlank()) {
                throw new IllegalArgumentException("El Comprobante de Crédito Fiscal (DTE-03) exige el NIT o DUI del receptor.");
            }
        }
        if (factura.getTipoDte() == TipoDte.NOTA_CREDITO_05 && factura.getFacturaRelacionadaId() == null) {
            throw new IllegalArgumentException("La Nota de Crédito (DTE-05) debe estar vinculada a un DTE previo.");
        }
        if (factura.getItems() == null || factura.getItems().isEmpty()) {
            throw new IllegalArgumentException("La factura debe contener al menos un ítem.");
        }
    }

    /**
     * Calcula totales gravados, exentos, no sujetos, IVA, retención/percepción y total en letras.
     */
    public void calcularTotalesTributarios(Factura factura, Sucursal sucursal, boolean aplicarRetencion1Porciento) {
        BigDecimal tasaIva = (sucursal.getPorcentajeIva() != null
                ? sucursal.getPorcentajeIva()
                : new BigDecimal("13.00"))
                .divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP);

        BigDecimal totalGravada = BigDecimal.ZERO;
        BigDecimal totalExenta = BigDecimal.ZERO;
        BigDecimal totalNoSujeta = BigDecimal.ZERO;

        int num = 1;
        for (ItemFactura item : factura.getItems()) {
            item.setNumeroItem(num++);
            BigDecimal cant = BigDecimal.valueOf(item.getCantidad());
            BigDecimal desc = item.getDescuento() != null ? item.getDescuento() : BigDecimal.ZERO;
            BigDecimal subtotalLinea = item.getPrecioUnitario().multiply(cant).subtract(desc).setScale(2, RoundingMode.HALF_UP);
            if (subtotalLinea.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("El descuento no puede superar el subtotal de la línea #" + item.getNumeroItem());
            }

            if (item.getVentaExenta() != null && item.getVentaExenta().compareTo(BigDecimal.ZERO) > 0) {
                item.setVentaExenta(subtotalLinea);
                item.setVentaGravada(BigDecimal.ZERO);
                item.setVentaNoSujeta(BigDecimal.ZERO);
                totalExenta = totalExenta.add(subtotalLinea);
            } else if (item.getVentaNoSujeta() != null && item.getVentaNoSujeta().compareTo(BigDecimal.ZERO) > 0) {
                item.setVentaNoSujeta(subtotalLinea);
                item.setVentaGravada(BigDecimal.ZERO);
                item.setVentaExenta(BigDecimal.ZERO);
                totalNoSujeta = totalNoSujeta.add(subtotalLinea);
            } else {
                item.setVentaGravada(subtotalLinea);
                item.setVentaExenta(BigDecimal.ZERO);
                item.setVentaNoSujeta(BigDecimal.ZERO);
                totalGravada = totalGravada.add(subtotalLinea);
            }
        }

        totalGravada = totalGravada.setScale(2, RoundingMode.HALF_UP);
        totalExenta = totalExenta.setScale(2, RoundingMode.HALF_UP);
        totalNoSujeta = totalNoSujeta.setScale(2, RoundingMode.HALF_UP);

        BigDecimal montoIva = totalGravada.multiply(tasaIva).setScale(2, RoundingMode.HALF_UP);
        BigDecimal ivaRetenido = aplicarRetencion1Porciento && totalGravada.compareTo(new BigDecimal("100.00")) >= 0
                ? totalGravada.multiply(new BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal totalPagar = totalGravada
                .add(totalExenta)
                .add(totalNoSujeta)
                .add(montoIva)
                .subtract(ivaRetenido)
                .setScale(2, RoundingMode.HALF_UP);

        factura.setTotalGravada(totalGravada);
        factura.setTotalExenta(totalExenta);
        factura.setTotalNoSujeta(totalNoSujeta);
        factura.setMontoIva(montoIva);
        factura.setIvaRetenido(ivaRetenido);
        factura.setIvaPercibido(BigDecimal.ZERO);
        factura.setTotalPagar(totalPagar);
        factura.setTotalEnLetras(NumeroALetrasUtil.convertir(totalPagar, sucursal.getMonedaNombre()));
    }

    private String normalizarCodigo4(String valor, String fallback) {
        if (valor == null || valor.isBlank()) return fallback;
        String limpio = valor.trim().toUpperCase();
        return limpio.length() >= 4 ? limpio.substring(0, 4) : String.format("%-4s", limpio).replace(' ', '0');
    }
}
