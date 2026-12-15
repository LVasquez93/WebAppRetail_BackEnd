package com.retail.cotizador;

import com.retail.cotizador.clientes.entity.Cliente;
import com.retail.cotizador.clientes.repository.ClienteRepository;
import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.empresas.repository.EmpresaRepository;
import com.retail.cotizador.equipos.entity.Equipo;
import com.retail.cotizador.equipos.repository.EquipoRepository;
import com.retail.cotizador.facturacion.dto.*;
import com.retail.cotizador.facturacion.entity.EstadoDte;
import com.retail.cotizador.facturacion.entity.TipoDte;
import com.retail.cotizador.facturacion.service.DtePdfService;
import com.retail.cotizador.facturacion.service.FacturacionService;
import com.retail.cotizador.inventario.entity.EstadoSerie;
import com.retail.cotizador.inventario.repository.EquipoSerieRepository;
import com.retail.cotizador.inventario.repository.InventarioStockRepository;
import com.retail.cotizador.sucursales.entity.Sucursal;
import com.retail.cotizador.sucursales.repository.SucursalRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FacturacionServiceIntegrationTest {

    @Autowired
    private FacturacionService facturacionService;

    @Autowired
    private DtePdfService dtePdfService;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private SucursalRepository sucursalRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private InventarioStockRepository stockRepository;

    @Autowired
    private EquipoSerieRepository serieRepository;

    @Test
    void testFlujoCompletoCompraVentaDte03NotaCreditoYPdf() {
        Empresa emp = empresaRepository.save(Empresa.builder()
                .nombre("EMPRESA DTE TEST")
                .razonSocial("EMPRESA DTE TEST SA DE CV")
                .nit("0614-101090-101-1")
                .nrc("998877-6")
                .ambienteDte("00")
                .build());

        Sucursal suc = sucursalRepository.save(Sucursal.builder()
                .empresaId(emp.getId())
                .codigo("SUC-DTE-" + System.currentTimeMillis())
                .nombre("Sucursal DTE Prueba")
                .razonSocial("EMPRESA DTE TEST SA DE CV")
                .codEstableMh("M001")
                .codPuntoVentaMh("P001")
                .porcentajeIva(new BigDecimal("13.00"))
                .monedaNombre("DOLARES")
                .monedaSimbolo("$")
                .build());

        Cliente cli = clienteRepository.save(Cliente.builder()
                .empresaId(emp.getId())
                .sucursalId(suc.getId())
                .razonSocial("COMPRADOR CONTRIBUYENTE SA")
                .nit("0614-202095-102-3")
                .nrc("112233-4")
                .correo("dte@comprador.com")
                .build());

        Equipo eq = equipoRepository.save(Equipo.builder()
                .empresaId(emp.getId())
                .sucursalId(suc.getId())
                .descripcion("TERMINAL POS ELO TOUCH 15E3")
                .partNumber("ELO-15E3-DTE")
                .precioReferencial(new BigDecimal("450.00"))
                .requiereSerie(true)
                .build());

        String s1 = "SN-DTE-" + System.currentTimeMillis() + "-1";
        String s2 = "SN-DTE-" + System.currentTimeMillis() + "-2";

        // 1. Registrar Compra -> crea capa FIFO + seriales DISPONIBLE
        FacturaDto compra = facturacionService.registrarCompra(FacturaCompraRequestDto.builder()
                .empresaId(emp.getId())
                .sucursalId(suc.getId())
                .proveedorNombre("DISTRIBUIDOR MAYORISTA SV")
                .numeroFacturaProveedor("PROV-" + System.currentTimeMillis())
                .items(List.of(FacturaCompraRequestDto.ItemCompraRequestDto.builder()
                        .equipoId(eq.getId())
                        .cantidad(2)
                        .costoUnitario(new BigDecimal("300.00"))
                        .numeroSeries(List.of(s1, s2))
                        .build()))
                .build(), "admin");

        assertNotNull(compra.getId());
        assertEquals(2, stockRepository.findByEmpresaIdAndSucursalIdAndEquipoId(emp.getId(), suc.getId(), eq.getId())
                .orElseThrow().getCantidadDisponible());

        // 2. Emitir Venta DTE-03 (CCF) -> descuenta FIFO, marca s1 DESPACHADO y transmite MH
        FacturaDto venta = facturacionService.emitirVenta(FacturaVentaRequestDto.builder()
                .empresaId(emp.getId())
                .sucursalId(suc.getId())
                .clienteId(cli.getId())
                .tipoDte(TipoDte.CCF_03)
                .condicionOperacion(1)
                .items(List.of(ItemFacturaRequestDto.builder()
                        .equipoId(eq.getId())
                        .cantidad(1)
                        .precioUnitario(new BigDecimal("500.00"))
                        .numeroSeries(List.of(s1))
                        .build()))
                .build(), "vendedor1");

        assertEquals(EstadoDte.TRANSMITIDO_MH, venta.getEstadoDte());
        assertNotNull(venta.getSelloRecibido());
        assertEquals(0, new BigDecimal("565.00").compareTo(venta.getTotalPagar()));
        assertEquals(EstadoSerie.DESPACHADO, serieRepository.findByEmpresaIdAndNumeroSerie(emp.getId(), s1).orElseThrow().getEstado());

        // Verificar generación de PDF oficial DTE
        byte[] pdfBytes = dtePdfService.generarPdfDte(venta.getId(), emp.getId(), suc.getId());
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 1000);

        // 3. Emitir Nota de Crédito (DTE-05) -> revierte s1 a DISPONIBLE y stock a 2
        FacturaDto nc = facturacionService.emitirNotaCredito(venta.getId(), NotaCreditoRequestDto.builder()
                .observaciones("Devolución por cambio de modelo")
                .build(), emp.getId(), "gerente");

        assertEquals(TipoDte.NOTA_CREDITO_05, nc.getTipoDte());
        assertEquals(EstadoDte.TRANSMITIDO_MH, nc.getEstadoDte());
        assertEquals(EstadoSerie.DISPONIBLE, serieRepository.findByEmpresaIdAndNumeroSerie(emp.getId(), s1).orElseThrow().getEstado());
        assertEquals(2, stockRepository.findByEmpresaIdAndSucursalIdAndEquipoId(emp.getId(), suc.getId(), eq.getId())
                .orElseThrow().getCantidadDisponible());
    }
}
