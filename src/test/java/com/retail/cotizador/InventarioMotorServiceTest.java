package com.retail.cotizador;

import com.retail.cotizador.equipos.entity.Equipo;
import com.retail.cotizador.equipos.repository.EquipoRepository;
import com.retail.cotizador.inventario.dto.EntradaFacturaRequest;
import com.retail.cotizador.inventario.dto.ReversionFacturaRequest;
import com.retail.cotizador.inventario.dto.SalidaFacturaRequest;
import com.retail.cotizador.inventario.dto.SerieHistorialDto;
import com.retail.cotizador.inventario.entity.*;
import com.retail.cotizador.inventario.repository.EquipoSerieRepository;
import com.retail.cotizador.inventario.repository.InventarioCapaFifoRepository;
import com.retail.cotizador.inventario.repository.InventarioStockRepository;
import com.retail.cotizador.inventario.service.InventarioConsultaService;
import com.retail.cotizador.inventario.service.InventarioMotorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class InventarioMotorServiceTest {

    @Autowired
    private InventarioMotorService motorService;

    @Autowired
    private InventarioConsultaService consultaService;

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private InventarioStockRepository stockRepository;

    @Autowired
    private InventarioCapaFifoRepository capaFifoRepository;

    @Autowired
    private EquipoSerieRepository serieRepository;

    @Test
    void testConsumoFifoMulticapaYStockNegativoProhibido() {
        Equipo equipo = equipoRepository.save(Equipo.builder()
                .descripcion("ETIQUETAS TERMICAS 4X6 ROLL")
                .partNumber("ETQ-4X6-TEST")
                .empresaId(1L)
                .sucursalId(1L)
                .requiereSerie(false)
                .build());

        // Entrada 1: 5 unidades a $10.00
        motorService.registrarEntradaPorFacturaCompra(EntradaFacturaRequest.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .equipoId(equipo.getId())
                .facturaId(101L)
                .numeroFactura("FC-001")
                .cantidad(5)
                .costoUnitario(new BigDecimal("10.00"))
                .fechaIngreso(LocalDateTime.now().minusDays(2))
                .usuarioResponsable("admin")
                .build());

        // Entrada 2: 5 unidades a $15.00
        motorService.registrarEntradaPorFacturaCompra(EntradaFacturaRequest.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .equipoId(equipo.getId())
                .facturaId(102L)
                .numeroFactura("FC-002")
                .cantidad(5)
                .costoUnitario(new BigDecimal("15.00"))
                .fechaIngreso(LocalDateTime.now().minusDays(1))
                .usuarioResponsable("admin")
                .build());

        // Salida de 7 unidades: debe consumir 5 @ $10 + 2 @ $15 = $80.00
        KardexMovimiento salida = motorService.registrarSalidaPorFacturaVenta(SalidaFacturaRequest.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .equipoId(equipo.getId())
                .facturaId(201L)
                .numeroFactura("FV-001")
                .clienteId(10L)
                .cantidad(7)
                .usuarioResponsable("vendedor1")
                .build());

        assertEquals(0, new BigDecimal("80.0000").compareTo(salida.getCostoTotal()));
        assertEquals(3, salida.getSaldoCantidadResultante());
        assertEquals(0, new BigDecimal("45.0000").compareTo(salida.getValorSaldoResultante()));

        List<InventarioCapaFifo> capasActivas = capaFifoRepository.findCapasActivasFifo(1L, 1L, equipo.getId());
        assertEquals(1, capasActivas.size());
        assertEquals(3, capasActivas.get(0).getCantidadDisponible());

        // Intentar vender 4 cuando solo quedan 3 debe fallar
        assertThrows(IllegalStateException.class, () ->
                motorService.registrarSalidaPorFacturaVenta(SalidaFacturaRequest.builder()
                        .empresaId(1L)
                        .sucursalId(1L)
                        .equipoId(equipo.getId())
                        .facturaId(202L)
                        .numeroFactura("FV-002")
                        .clienteId(10L)
                        .cantidad(4)
                        .usuarioResponsable("vendedor1")
                        .build()));
    }

    @Test
    void testTrazabilidadSerialesUnicidadYReversion() {
        Equipo impresora = equipoRepository.save(Equipo.builder()
                .descripcion("IMPRESORA ZEBRA ZD220 SERIALIZADA")
                .partNumber("ZD220-TEST-SER")
                .empresaId(1L)
                .sucursalId(1L)
                .requiereSerie(true)
                .build());

        String s1 = "SN-TEST-" + System.currentTimeMillis() + "-A";
        String s2 = "SN-TEST-" + System.currentTimeMillis() + "-B";

        motorService.registrarEntradaPorFacturaCompra(EntradaFacturaRequest.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .equipoId(impresora.getId())
                .facturaId(301L)
                .numeroFactura("FC-301")
                .cantidad(2)
                .costoUnitario(new BigDecimal("250.00"))
                .numeroSeries(List.of(s1, s2))
                .usuarioResponsable("admin")
                .build());

        // Serial duplicado en la misma empresa debe fallar
        assertThrows(IllegalStateException.class, () ->
                motorService.registrarEntradaPorFacturaCompra(EntradaFacturaRequest.builder()
                        .empresaId(1L)
                        .sucursalId(1L)
                        .equipoId(impresora.getId())
                        .facturaId(302L)
                        .numeroFactura("FC-302")
                        .cantidad(1)
                        .costoUnitario(new BigDecimal("250.00"))
                        .numeroSeries(List.of(s1))
                        .usuarioResponsable("admin")
                        .build()));

        // Venta de s1
        motorService.registrarSalidaPorFacturaVenta(SalidaFacturaRequest.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .equipoId(impresora.getId())
                .facturaId(401L)
                .numeroFactura("FV-401")
                .clienteId(20L)
                .cantidad(1)
                .numeroSeries(List.of(s1))
                .usuarioResponsable("vendedor1")
                .build());

        EquipoSerie serieVendida = serieRepository.findByEmpresaIdAndNumeroSerie(1L, s1).orElseThrow();
        assertEquals(EstadoSerie.DESPACHADO, serieVendida.getEstado());
        assertEquals(401L, serieVendida.getFacturaVentaId());

        // Reversión por Nota de Crédito
        KardexMovimiento reversion = motorService.registrarReversionPorNotaCreditoOAnulacion(ReversionFacturaRequest.builder()
                .empresaId(1L)
                .sucursalId(1L)
                .equipoId(impresora.getId())
                .facturaOrigenId(401L)
                .facturaDocumentoReversionId(501L)
                .numeroDocumentoReversion("NC-501")
                .tipoMovimiento(TipoMovimientoKardex.DEVOLUCION_NOTA_CREDITO)
                .cantidad(1)
                .numeroSeries(List.of(s1))
                .usuarioResponsable("gerente")
                .build());

        assertEquals(2, reversion.getSaldoCantidadResultante());
        EquipoSerie serieRevertida = serieRepository.findByEmpresaIdAndNumeroSerie(1L, s1).orElseThrow();
        assertEquals(EstadoSerie.DISPONIBLE, serieRevertida.getEstado());
        assertNull(serieRevertida.getFacturaVentaId());

        // Verificar consultas paginadas e historial de serie (Fase 2)
        var stockPage = consultaService.consultarStock(1L, 1L, false, "ZD220", PageRequest.of(0, 10));
        assertFalse(stockPage.isEmpty());

        var kardexPage = consultaService.consultarKardex(1L, 1L, impresora.getId(), null, null, null, s1, PageRequest.of(0, 10));
        assertEquals(3, kardexPage.getTotalElements());

        SerieHistorialDto historial = consultaService.consultarHistorialSerie(1L, 1L, s1);
        assertEquals(s1, historial.getSerie().getNumeroSerie());
        assertEquals(3, historial.getMovimientos().size());
    }
}
