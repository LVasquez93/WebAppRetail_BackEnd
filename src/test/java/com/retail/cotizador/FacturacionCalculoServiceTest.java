package com.retail.cotizador;

import com.retail.cotizador.facturacion.entity.*;
import com.retail.cotizador.facturacion.service.FacturacionCalculoService;
import com.retail.cotizador.sucursales.entity.Sucursal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FacturacionCalculoServiceTest {

    @Autowired
    private FacturacionCalculoService calculoService;

    @Test
    void testCalculoTributarioYNumeroControlDte03() {
        Sucursal suc = Sucursal.builder()
                .empresaId(1L)
                .codEstableMh("M001")
                .codPuntoVentaMh("P001")
                .porcentajeIva(new BigDecimal("13.00"))
                .monedaNombre("DOLARES")
                .build();

        String codigoGen = calculoService.generarCodigoGeneracion();
        assertEquals(36, codigoGen.length());
        assertEquals(codigoGen.toUpperCase(), codigoGen);

        String numeroControl = calculoService.generarNumeroControl(1L, suc, TipoDte.CCF_03);
        assertTrue(numeroControl.startsWith("DTE-03-M001P001-"));
        assertEquals(31, numeroControl.length());

        Factura factura = Factura.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .tipoOperacion(TipoOperacionFacturacion.VENTA)
                .tipoDte(TipoDte.CCF_03)
                .codigoGeneracion(codigoGen)
                .numeroControl(numeroControl)
                .receptorNombre("CLIENTE CONTRIBUYENTE SA DE CV")
                .receptorNitDui("0614-010190-101-2")
                .receptorNrc("123456-7")
                .usuarioEmisor("admin")
                .build();

        factura.addItem(ItemFactura.builder()
                .equipoId(1L)
                .descripcion("IMPRESORA ZEBRA ZT411")
                .cantidad(2)
                .precioUnitario(new BigDecimal("100.00"))
                .descuento(BigDecimal.ZERO)
                .build());

        calculoService.validarRequisitosFiscales(factura);
        calculoService.calcularTotalesTributarios(factura, suc, true);

        assertEquals(0, new BigDecimal("200.00").compareTo(factura.getTotalGravada()));
        assertEquals(0, new BigDecimal("26.00").compareTo(factura.getMontoIva()));
        assertEquals(0, new BigDecimal("2.00").compareTo(factura.getIvaRetenido()));
        assertEquals(0, new BigDecimal("224.00").compareTo(factura.getTotalPagar()));
        assertTrue(factura.getTotalEnLetras().contains("DOSCIENTOS VEINTICUATRO DOLARES"));
    }

    @Test
    void testValidacionCcfExigeNrcYNotaCreditoExigeDocumentoRelacionado() {
        Factura ccfSinNrc = Factura.builder()
                .tipoDte(TipoDte.CCF_03)
                .receptorNitDui("0614-010190-101-2")
                .build();
        ccfSinNrc.addItem(ItemFactura.builder().equipoId(1L).descripcion("ITEM").cantidad(1).precioUnitario(BigDecimal.TEN).build());

        assertThrows(IllegalArgumentException.class, () -> calculoService.validarRequisitosFiscales(ccfSinNrc));

        Factura ncSinOrigen = Factura.builder()
                .tipoDte(TipoDte.NOTA_CREDITO_05)
                .build();
        ncSinOrigen.addItem(ItemFactura.builder().equipoId(1L).descripcion("ITEM").cantidad(1).precioUnitario(BigDecimal.TEN).build());

        assertThrows(IllegalArgumentException.class, () -> calculoService.validarRequisitosFiscales(ncSinOrigen));
    }
}
