package com.retail.cotizador.facturacion.service;

import com.retail.cotizador.clientes.entity.Cliente;
import com.retail.cotizador.clientes.repository.ClienteRepository;
import com.retail.cotizador.common.exception.ResourceNotFoundException;
import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.empresas.repository.EmpresaRepository;
import com.retail.cotizador.equipos.entity.Equipo;
import com.retail.cotizador.equipos.repository.EquipoRepository;
import com.retail.cotizador.facturacion.dto.*;
import com.retail.cotizador.facturacion.entity.*;
import com.retail.cotizador.facturacion.repository.DteBitacoraTransmisionRepository;
import com.retail.cotizador.facturacion.repository.FacturaRepository;
import com.retail.cotizador.inventario.dto.EntradaFacturaRequest;
import com.retail.cotizador.inventario.dto.ReversionFacturaRequest;
import com.retail.cotizador.inventario.dto.SalidaFacturaRequest;
import com.retail.cotizador.inventario.entity.TipoMovimientoKardex;
import com.retail.cotizador.inventario.service.InventarioMotorService;
import com.retail.cotizador.sucursales.entity.Sucursal;
import com.retail.cotizador.sucursales.repository.SucursalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orquestador transaccional del Módulo de Facturación Electrónica (DTE).
 * Único módulo autorizado para invocar a InventarioMotorService.
 */
@Service
@RequiredArgsConstructor
public class FacturacionService {

    private final FacturaRepository facturaRepository;
    private final DteBitacoraTransmisionRepository bitacoraRepository;
    private final FacturacionCalculoService calculoService;
    private final DteTransmisionPort dteTransmisionPort;
    private final InventarioMotorService inventarioMotorService;
    private final EmpresaRepository empresaRepository;
    private final SucursalRepository sucursalRepository;
    private final ClienteRepository clienteRepository;
    private final EquipoRepository equipoRepository;

    @Transactional(rollbackFor = Exception.class)
    public FacturaDto emitirVenta(FacturaVentaRequestDto req, String usuarioEmisor) {
        if (req.getTipoDte() != TipoDte.FACTURA_01 && req.getTipoDte() != TipoDte.CCF_03) {
            throw new IllegalArgumentException("Para ventas solo se permite TipoDte FACTURA_01 o CCF_03.");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new IllegalArgumentException("La factura de venta debe incluir al menos un ítem.");
        }

        Empresa empresa = obtenerEmpresa(req.getEmpresaId());
        Sucursal sucursal = obtenerSucursalValidada(req.getSucursalId(), empresa.getId());

        Cliente cliente = req.getClienteId() != null
                ? clienteRepository.findById(req.getClienteId())
                        .orElseThrow(() -> new ResourceNotFoundException("Cliente", "id", req.getClienteId()))
                : null;

        String receptorNombre = firstNonBlank(req.getReceptorNombre(), cliente != null ? cliente.getRazonSocial() : null, "CLIENTE CONSUMIDOR FINAL");
        String receptorNitDui = firstNonBlank(req.getReceptorNitDui(), cliente != null ? firstNonBlank(cliente.getNit(), cliente.getDui(), null) : null, null);
        String receptorNrc = firstNonBlank(req.getReceptorNrc(), cliente != null ? cliente.getNrc() : null, null);
        String receptorCorreo = firstNonBlank(req.getReceptorCorreo(), cliente != null ? cliente.getCorreo() : null, null);

        Factura factura = Factura.builder()
                .empresaId(empresa.getId())
                .sucursalId(sucursal.getId())
                .clienteId(cliente != null ? cliente.getId() : null)
                .cotizacionOrigenId(req.getCotizacionOrigenId())
                .tipoOperacion(TipoOperacionFacturacion.VENTA)
                .tipoDte(req.getTipoDte())
                .codigoGeneracion(calculoService.generarCodigoGeneracion())
                .numeroControl(calculoService.generarNumeroControl(empresa.getId(), sucursal, req.getTipoDte()))
                .estadoDte(EstadoDte.BORRADOR)
                .fechaEmision(LocalDate.now())
                .horaEmision(LocalTime.now())
                .condicionOperacion(req.getCondicionOperacion() != null ? req.getCondicionOperacion() : 1)
                .receptorNombre(receptorNombre)
                .receptorNitDui(receptorNitDui)
                .receptorNrc(receptorNrc)
                .receptorCorreo(receptorCorreo)
                .observaciones(req.getObservaciones())
                .usuarioEmisor(usuarioEmisor)
                .build();

        Map<Long, List<String>> seriesPorEquipo = new LinkedHashMap<>();
        for (ItemFacturaRequestDto itemReq : req.getItems()) {
            Equipo equipo = obtenerEquipoValidado(itemReq.getEquipoId(), empresa.getId());
            ItemFactura item = construirItemFactura(itemReq, equipo);
            factura.addItem(item);
            seriesPorEquipo.put(equipo.getId(), itemReq.getNumeroSeries());
        }

        calculoService.validarRequisitosFiscales(factura);
        calculoService.calcularTotalesTributarios(factura, sucursal, req.isAplicarRetencion1Porciento());

        factura = facturaRepository.save(factura);

        // Descuento atómico de Inventario FIFO + Seriales + Kardex
        for (ItemFactura item : factura.getItems()) {
            inventarioMotorService.registrarSalidaPorFacturaVenta(SalidaFacturaRequest.builder()
                    .empresaId(empresa.getId())
                    .sucursalId(sucursal.getId())
                    .equipoId(item.getEquipoId())
                    .facturaId(factura.getId())
                    .numeroFactura(factura.getNumeroControl())
                    .clienteId(factura.getClienteId())
                    .cantidad(item.getCantidad())
                    .numeroSeries(seriesPorEquipo.get(item.getEquipoId()))
                    .usuarioResponsable(usuarioEmisor)
                    .observaciones("Salida por emisión " + factura.getTipoDte().getCodigoMh())
                    .build());
        }

        // Transmisión en línea al Ministerio de Hacienda (con fallback automático a CONTINGENCIA)
        DteTransmisionResult txResult = dteTransmisionPort.transmitirDte(factura, empresa, sucursal);
        aplicarResultadoTransmision(factura, txResult, "RECEPCION_DTE");
        factura = facturaRepository.save(factura);

        return mapToDto(factura, sucursal.getNombre());
    }

    @Transactional(rollbackFor = Exception.class)
    public FacturaDto registrarCompra(FacturaCompraRequestDto req, String usuarioEmisor) {
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new IllegalArgumentException("La factura de compra debe incluir al menos un ítem.");
        }

        Empresa empresa = obtenerEmpresa(req.getEmpresaId());
        Sucursal sucursal = obtenerSucursalValidada(req.getSucursalId(), empresa.getId());

        String numeroDoc = (req.getNumeroFacturaProveedor() != null && !req.getNumeroFacturaProveedor().isBlank())
                ? req.getNumeroFacturaProveedor().trim()
                : calculoService.generarNumeroControl(empresa.getId(), sucursal, TipoDte.COMPRA_INTERNA);

        Factura factura = Factura.builder()
                .empresaId(empresa.getId())
                .sucursalId(sucursal.getId())
                .tipoOperacion(TipoOperacionFacturacion.COMPRA)
                .tipoDte(TipoDte.COMPRA_INTERNA)
                .codigoGeneracion(calculoService.generarCodigoGeneracion())
                .numeroControl(numeroDoc)
                .estadoDte(EstadoDte.TRANSMITIDO_MH)
                .fechaEmision(LocalDate.now())
                .horaEmision(LocalTime.now())
                .condicionOperacion(1)
                .receptorNombre(firstNonBlank(req.getProveedorNombre(), "PROVEEDOR GENERAL", "PROVEEDOR GENERAL"))
                .receptorNitDui(req.getProveedorNit())
                .observaciones(req.getObservaciones())
                .usuarioEmisor(usuarioEmisor)
                .build();

        Map<Long, List<String>> seriesPorEquipo = new LinkedHashMap<>();
        for (FacturaCompraRequestDto.ItemCompraRequestDto itemReq : req.getItems()) {
            Equipo equipo = obtenerEquipoValidado(itemReq.getEquipoId(), empresa.getId());
            String serialesTexto = (itemReq.getNumeroSeries() != null && !itemReq.getNumeroSeries().isEmpty())
                    ? String.join(", ", itemReq.getNumeroSeries())
                    : null;

            factura.addItem(ItemFactura.builder()
                    .equipoId(equipo.getId())
                    .descripcion(equipo.getDescripcion())
                    .partNumber(equipo.getPartNumber())
                    .cantidad(itemReq.getCantidad())
                    .precioUnitario(itemReq.getCostoUnitario())
                    .descuento(BigDecimal.ZERO)
                    .serialesAsignados(serialesTexto)
                    .build());
            seriesPorEquipo.put(equipo.getId(), itemReq.getNumeroSeries());
        }

        calculoService.calcularTotalesTributarios(factura, sucursal, false);
        factura = facturaRepository.save(factura);

        // Ingreso atómico de capas FIFO + Seriales + Kardex
        for (ItemFactura item : factura.getItems()) {
            inventarioMotorService.registrarEntradaPorFacturaCompra(EntradaFacturaRequest.builder()
                    .empresaId(empresa.getId())
                    .sucursalId(sucursal.getId())
                    .equipoId(item.getEquipoId())
                    .facturaId(factura.getId())
                    .numeroFactura(factura.getNumeroControl())
                    .cantidad(item.getCantidad())
                    .costoUnitario(item.getPrecioUnitario())
                    .numeroSeries(seriesPorEquipo.get(item.getEquipoId()))
                    .usuarioResponsable(usuarioEmisor)
                    .observaciones("Entrada por compra a proveedor: " + factura.getReceptorNombre())
                    .build());
        }

        return mapToDto(factura, sucursal.getNombre());
    }

    @Transactional(rollbackFor = Exception.class)
    public FacturaDto emitirNotaCredito(Long facturaOrigenId, NotaCreditoRequestDto req, Long empresaRestringida, String usuarioEmisor) {
        Factura origen = facturaRepository.findByIdWithItems(facturaOrigenId)
                .orElseThrow(() -> new ResourceNotFoundException("Factura", "id", facturaOrigenId));

        if (empresaRestringida != null && !empresaRestringida.equals(origen.getEmpresaId())) {
            throw new IllegalStateException("No tiene permiso para operar sobre una factura de otra empresa.");
        }
        if (origen.getTipoOperacion() != TipoOperacionFacturacion.VENTA) {
            throw new IllegalStateException("Solo se pueden emitir Notas de Crédito sobre facturas de venta.");
        }
        if (origen.getEstadoDte() == EstadoDte.INVALIDADO) {
            throw new IllegalStateException("No se puede emitir Nota de Crédito sobre un DTE invalidado.");
        }

        Empresa empresa = obtenerEmpresa(origen.getEmpresaId());
        Sucursal sucursal = obtenerSucursalValidada(origen.getSucursalId(), empresa.getId());

        Factura notaCredito = Factura.builder()
                .empresaId(empresa.getId())
                .sucursalId(sucursal.getId())
                .clienteId(origen.getClienteId())
                .facturaRelacionadaId(origen.getId())
                .tipoOperacion(TipoOperacionFacturacion.NOTA_CREDITO)
                .tipoDte(TipoDte.NOTA_CREDITO_05)
                .codigoGeneracion(calculoService.generarCodigoGeneracion())
                .numeroControl(calculoService.generarNumeroControl(empresa.getId(), sucursal, TipoDte.NOTA_CREDITO_05))
                .estadoDte(EstadoDte.BORRADOR)
                .fechaEmision(LocalDate.now())
                .horaEmision(LocalTime.now())
                .condicionOperacion(origen.getCondicionOperacion())
                .receptorNombre(origen.getReceptorNombre())
                .receptorNitDui(origen.getReceptorNitDui())
                .receptorNrc(origen.getReceptorNrc())
                .receptorCorreo(origen.getReceptorCorreo())
                .observaciones(req.getObservaciones())
                .usuarioEmisor(usuarioEmisor)
                .build();

        Map<Long, List<String>> seriesPorEquipo = new LinkedHashMap<>();
        List<ItemFacturaRequestDto> itemsReq = (req.getItems() != null && !req.getItems().isEmpty())
                ? req.getItems()
                : origen.getItems().stream().map(it -> ItemFacturaRequestDto.builder()
                        .equipoId(it.getEquipoId())
                        .descripcion(it.getDescripcion())
                        .cantidad(it.getCantidad())
                        .precioUnitario(it.getPrecioUnitario())
                        .descuento(it.getDescuento())
                        .numeroSeries(parseSeriales(it.getSerialesAsignados()))
                        .build()).toList();

        for (ItemFacturaRequestDto itemReq : itemsReq) {
            Equipo equipo = obtenerEquipoValidado(itemReq.getEquipoId(), empresa.getId());
            notaCredito.addItem(construirItemFactura(itemReq, equipo));
            seriesPorEquipo.put(equipo.getId(), itemReq.getNumeroSeries());
        }

        calculoService.validarRequisitosFiscales(notaCredito);
        calculoService.calcularTotalesTributarios(notaCredito, sucursal, false);
        notaCredito = facturaRepository.save(notaCredito);

        for (ItemFactura item : notaCredito.getItems()) {
            inventarioMotorService.registrarReversionPorNotaCreditoOAnulacion(ReversionFacturaRequest.builder()
                    .empresaId(empresa.getId())
                    .sucursalId(sucursal.getId())
                    .equipoId(item.getEquipoId())
                    .facturaOrigenId(origen.getId())
                    .facturaDocumentoReversionId(notaCredito.getId())
                    .numeroDocumentoReversion(notaCredito.getNumeroControl())
                    .tipoMovimiento(TipoMovimientoKardex.DEVOLUCION_NOTA_CREDITO)
                    .cantidad(item.getCantidad())
                    .numeroSeries(seriesPorEquipo.get(item.getEquipoId()))
                    .usuarioResponsable(usuarioEmisor)
                    .observaciones("Nota de Crédito DTE-05 sobre " + origen.getNumeroControl())
                    .build());
        }

        DteTransmisionResult txResult = dteTransmisionPort.transmitirDte(notaCredito, empresa, sucursal);
        aplicarResultadoTransmision(notaCredito, txResult, "RECEPCION_DTE");
        notaCredito = facturaRepository.save(notaCredito);

        return mapToDto(notaCredito, sucursal.getNombre());
    }

    @Transactional(rollbackFor = Exception.class)
    public FacturaDto invalidarDte(Long facturaId, InvalidacionDteRequestDto req, Long empresaRestringida, String usuarioEmisor) {
        Factura factura = facturaRepository.findByIdWithItems(facturaId)
                .orElseThrow(() -> new ResourceNotFoundException("Factura", "id", facturaId));

        if (empresaRestringida != null && !empresaRestringida.equals(factura.getEmpresaId())) {
            throw new IllegalStateException("No tiene permiso para invalidar un DTE de otra empresa.");
        }
        if (factura.getEstadoDte() == EstadoDte.INVALIDADO) {
            throw new IllegalStateException("El documento ya se encuentra invalidado.");
        }

        Empresa empresa = obtenerEmpresa(factura.getEmpresaId());
        Sucursal sucursal = obtenerSucursalValidada(factura.getSucursalId(), empresa.getId());
        String motivo = firstNonBlank(req != null ? req.getMotivoInvalidacion() : null, "Invalidación solicitada por emisor", "Invalidación");

        DteTransmisionResult invResult = dteTransmisionPort.invalidarDte(factura, empresa, sucursal, motivo);
        aplicarResultadoTransmision(factura, invResult, "INVALIDACION");

        if (factura.getTipoOperacion() == TipoOperacionFacturacion.VENTA) {
            for (ItemFactura item : factura.getItems()) {
                inventarioMotorService.registrarReversionPorNotaCreditoOAnulacion(ReversionFacturaRequest.builder()
                        .empresaId(empresa.getId())
                        .sucursalId(sucursal.getId())
                        .equipoId(item.getEquipoId())
                        .facturaOrigenId(factura.getId())
                        .facturaDocumentoReversionId(factura.getId())
                        .numeroDocumentoReversion(factura.getNumeroControl())
                        .tipoMovimiento(TipoMovimientoKardex.REVERSION_ANULACION)
                        .cantidad(item.getCantidad())
                        .numeroSeries(parseSeriales(item.getSerialesAsignados()))
                        .usuarioResponsable(usuarioEmisor)
                        .observaciones("Reversión por invalidación DTE: " + motivo)
                        .build());
            }
        }

        factura = facturaRepository.save(factura);
        return mapToDto(factura, sucursal.getNombre());
    }

    @Transactional(rollbackFor = Exception.class)
    public FacturaDto reintentarTransmisionContingencia(Long facturaId, Long empresaRestringida) {
        Factura factura = facturaRepository.findByIdWithItems(facturaId)
                .orElseThrow(() -> new ResourceNotFoundException("Factura", "id", facturaId));

        if (empresaRestringida != null && !empresaRestringida.equals(factura.getEmpresaId())) {
            throw new IllegalStateException("No tiene permiso para retransmitir un DTE de otra empresa.");
        }
        if (factura.getEstadoDte() != EstadoDte.CONTINGENCIA && factura.getEstadoDte() != EstadoDte.RECHAZADO) {
            throw new IllegalStateException("Solo se pueden reintentar documentos en estado CONTINGENCIA o RECHAZADO.");
        }

        Empresa empresa = obtenerEmpresa(factura.getEmpresaId());
        Sucursal sucursal = obtenerSucursalValidada(factura.getSucursalId(), empresa.getId());

        DteTransmisionResult txResult = dteTransmisionPort.transmitirDte(factura, empresa, sucursal);
        aplicarResultadoTransmision(factura, txResult, "CONTINGENCIA");
        factura = facturaRepository.save(factura);

        return mapToDto(factura, sucursal.getNombre());
    }

    @Transactional(readOnly = true)
    public Page<FacturaDto> consultarFacturas(
            Long empresaId,
            Long sucursalId,
            TipoDte tipoDte,
            EstadoDte estadoDte,
            LocalDate desde,
            LocalDate hasta,
            String q,
            Pageable pageable) {

        Page<Factura> page = facturaRepository.filtrarFacturas(empresaId, sucursalId, tipoDte, estadoDte, desde, hasta, q, pageable);
        Set<Long> sucIds = page.getContent().stream().map(Factura::getSucursalId).collect(Collectors.toSet());
        Map<Long, Sucursal> sucMap = sucIds.isEmpty()
                ? Map.of()
                : sucursalRepository.findAllById(sucIds).stream().collect(Collectors.toMap(Sucursal::getId, Function.identity()));

        return page.map(f -> mapToDto(f, sucMap.get(f.getSucursalId()) != null ? sucMap.get(f.getSucursalId()).getNombre() : "Sucursal #" + f.getSucursalId()));
    }

    @Transactional(readOnly = true)
    public FacturaDto obtenerPorId(Long id, Long empresaRestringida, Long sucursalRestringida) {
        Factura factura = facturaRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura", "id", id));
        if (empresaRestringida != null && !empresaRestringida.equals(factura.getEmpresaId())) {
            throw new IllegalStateException("No tiene permiso para consultar facturas de otra empresa.");
        }
        if (sucursalRestringida != null && !sucursalRestringida.equals(factura.getSucursalId())) {
            throw new IllegalStateException("No tiene permiso para consultar facturas de otra sucursal.");
        }
        String sucNombre = sucursalRepository.findById(factura.getSucursalId())
                .map(Sucursal::getNombre)
                .orElse("Sucursal #" + factura.getSucursalId());
        return mapToDto(factura, sucNombre);
    }

    @Transactional(readOnly = true)
    public String obtenerJsonDte(Long id, Long empresaRestringida, Long sucursalRestringida) {
        Factura factura = facturaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura", "id", id));
        if (empresaRestringida != null && !empresaRestringida.equals(factura.getEmpresaId())) {
            throw new IllegalStateException("No tiene permiso para descargar el JSON DTE de otra empresa.");
        }
        if (sucursalRestringida != null && !sucursalRestringida.equals(factura.getSucursalId())) {
            throw new IllegalStateException("No tiene permiso para descargar el JSON DTE de otra sucursal.");
        }
        return factura.getJsonDteFirmado() != null ? factura.getJsonDteFirmado() : "{}";
    }

    private ItemFactura construirItemFactura(ItemFacturaRequestDto itemReq, Equipo equipo) {
        String serialesTexto = (itemReq.getNumeroSeries() != null && !itemReq.getNumeroSeries().isEmpty())
                ? String.join(", ", itemReq.getNumeroSeries())
                : null;
        BigDecimal precio = itemReq.getPrecioUnitario() != null
                ? itemReq.getPrecioUnitario()
                : (equipo.getPrecioReferencial() != null ? equipo.getPrecioReferencial() : BigDecimal.ZERO);

        ItemFactura item = ItemFactura.builder()
                .equipoId(equipo.getId())
                .descripcion(firstNonBlank(itemReq.getDescripcion(), equipo.getDescripcion(), equipo.getDescripcion()))
                .partNumber(equipo.getPartNumber())
                .cantidad(itemReq.getCantidad())
                .precioUnitario(precio)
                .descuento(itemReq.getDescuento() != null ? itemReq.getDescuento() : BigDecimal.ZERO)
                .serialesAsignados(serialesTexto)
                .build();

        if ("EXENTA".equalsIgnoreCase(itemReq.getTipoVenta())) {
            item.setVentaExenta(BigDecimal.ONE);
        } else if ("NO_SUJETA".equalsIgnoreCase(itemReq.getTipoVenta())) {
            item.setVentaNoSujeta(BigDecimal.ONE);
        }
        return item;
    }

    private void aplicarResultadoTransmision(Factura factura, DteTransmisionResult res, String tipoEvento) {
        factura.setEstadoDte(res.getEstadoResultante());
        if (res.getSelloRecibido() != null) {
            factura.setSelloRecibido(res.getSelloRecibido());
        }
        if (res.getJsonDteFirmado() != null) {
            factura.setJsonDteFirmado(res.getJsonDteFirmado());
        }

        bitacoraRepository.save(DteBitacoraTransmision.builder()
                .facturaId(factura.getId())
                .empresaId(factura.getEmpresaId())
                .tipoEvento(tipoEvento)
                .codigoRespuestaMh(res.getCodigoRespuestaMh())
                .estadoResultante(res.getEstadoResultante().name())
                .descripcionMensaje(res.getMensaje())
                .respuestaRawJson(res.getRespuestaRawJson())
                .build());
    }

    private Empresa obtenerEmpresa(Long empresaId) {
        if (empresaId == null) throw new IllegalArgumentException("Debe especificar la empresa.");
        return empresaRepository.findById(empresaId)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa", "id", empresaId));
    }

    private Sucursal obtenerSucursalValidada(Long sucursalId, Long empresaId) {
        if (sucursalId == null) throw new IllegalArgumentException("Debe especificar la sucursal.");
        Sucursal sucursal = sucursalRepository.findById(sucursalId)
                .orElseThrow(() -> new ResourceNotFoundException("Sucursal", "id", sucursalId));
        if (sucursal.getEmpresaId() != null && !sucursal.getEmpresaId().equals(empresaId)) {
            throw new IllegalStateException("La sucursal no pertenece a la empresa indicada.");
        }
        return sucursal;
    }

    private Equipo obtenerEquipoValidado(Long equipoId, Long empresaId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipo", "id", equipoId));
        if (equipo.getEmpresaId() != null && !equipo.getEmpresaId().equals(empresaId)) {
            throw new IllegalStateException("El equipo no pertenece a la empresa indicada.");
        }
        return equipo;
    }

    private List<String> parseSeriales(String serialesAsignados) {
        if (serialesAsignados == null || serialesAsignados.isBlank()) return List.of();
        return Arrays.stream(serialesAsignados.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String firstNonBlank(String a, String b, String fallback) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return fallback;
    }

    private FacturaDto mapToDto(Factura f, String sucursalNombre) {
        List<FacturaDto.ItemFacturaDto> itemsDto = f.getItems() == null ? List.of() : f.getItems().stream()
                .map(it -> FacturaDto.ItemFacturaDto.builder()
                        .id(it.getId())
                        .equipoId(it.getEquipoId())
                        .numeroItem(it.getNumeroItem())
                        .descripcion(it.getDescripcion())
                        .partNumber(it.getPartNumber())
                        .cantidad(it.getCantidad())
                        .precioUnitario(it.getPrecioUnitario())
                        .descuento(it.getDescuento())
                        .ventaGravada(it.getVentaGravada())
                        .ventaExenta(it.getVentaExenta())
                        .ventaNoSujeta(it.getVentaNoSujeta())
                        .serialesAsignados(it.getSerialesAsignados())
                        .build())
                .toList();

        return FacturaDto.builder()
                .id(f.getId())
                .empresaId(f.getEmpresaId())
                .sucursalId(f.getSucursalId())
                .sucursalNombre(sucursalNombre)
                .clienteId(f.getClienteId())
                .cotizacionOrigenId(f.getCotizacionOrigenId())
                .facturaRelacionadaId(f.getFacturaRelacionadaId())
                .tipoOperacion(f.getTipoOperacion())
                .tipoDte(f.getTipoDte())
                .codigoGeneracion(f.getCodigoGeneracion())
                .numeroControl(f.getNumeroControl())
                .selloRecibido(f.getSelloRecibido())
                .estadoDte(f.getEstadoDte())
                .fechaEmision(f.getFechaEmision())
                .horaEmision(f.getHoraEmision())
                .condicionOperacion(f.getCondicionOperacion())
                .receptorNombre(f.getReceptorNombre())
                .receptorNitDui(f.getReceptorNitDui())
                .receptorNrc(f.getReceptorNrc())
                .receptorCorreo(f.getReceptorCorreo())
                .totalGravada(f.getTotalGravada())
                .totalExenta(f.getTotalExenta())
                .totalNoSujeta(f.getTotalNoSujeta())
                .montoIva(f.getMontoIva())
                .ivaRetenido(f.getIvaRetenido())
                .ivaPercibido(f.getIvaPercibido())
                .totalPagar(f.getTotalPagar())
                .totalEnLetras(f.getTotalEnLetras())
                .observaciones(f.getObservaciones())
                .usuarioEmisor(f.getUsuarioEmisor())
                .items(itemsDto)
                .build();
    }
}
