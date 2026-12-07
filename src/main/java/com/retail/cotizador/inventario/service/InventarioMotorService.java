package com.retail.cotizador.inventario.service;

import com.retail.cotizador.common.exception.ResourceNotFoundException;
import com.retail.cotizador.equipos.entity.Equipo;
import com.retail.cotizador.equipos.repository.EquipoRepository;
import com.retail.cotizador.inventario.dto.EntradaFacturaRequest;
import com.retail.cotizador.inventario.dto.ReversionFacturaRequest;
import com.retail.cotizador.inventario.dto.SalidaFacturaRequest;
import com.retail.cotizador.inventario.entity.*;
import com.retail.cotizador.inventario.repository.EquipoSerieRepository;
import com.retail.cotizador.inventario.repository.InventarioCapaFifoRepository;
import com.retail.cotizador.inventario.repository.InventarioStockRepository;
import com.retail.cotizador.inventario.repository.KardexMovimientoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Motor transaccional de Inventario FIFO y Kardex Serializado.
 * REGLA RECTORA: Este servicio es el único punto autorizado para modificar existencias,
 * capas FIFO, números de serie y Kardex, y solo debe invocarse desde el Módulo de Facturación.
 */
@Service
@RequiredArgsConstructor
public class InventarioMotorService {

    private final InventarioCapaFifoRepository capaFifoRepository;
    private final InventarioStockRepository stockRepository;
    private final EquipoSerieRepository serieRepository;
    private final KardexMovimientoRepository kardexRepository;
    private final EquipoRepository equipoRepository;

    @Transactional(rollbackFor = Exception.class)
    public KardexMovimiento registrarEntradaPorFacturaCompra(EntradaFacturaRequest req) {
        validarDatosBase(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId(), req.getFacturaId(), req.getCantidad());
        if (req.getCostoUnitario() == null || req.getCostoUnitario().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El costo unitario debe ser mayor o igual a cero.");
        }

        Equipo equipo = obtenerEquipoValidado(req.getEquipoId(), req.getEmpresaId());
        List<String> seriesNormalizadas = normalizarYValidarSeriesEntrada(equipo, req.getEmpresaId(), req.getCantidad(), req.getNumeroSeries());

        LocalDateTime fechaIngreso = req.getFechaIngreso() != null ? req.getFechaIngreso() : LocalDateTime.now();
        String usuario = req.getUsuarioResponsable() != null ? req.getUsuarioResponsable() : "SISTEMA";

        InventarioCapaFifo capa = InventarioCapaFifo.builder()
                .empresaId(req.getEmpresaId())
                .sucursalId(req.getSucursalId())
                .equipoId(req.getEquipoId())
                .facturaId(req.getFacturaId())
                .numeroDocumento(req.getNumeroFactura())
                .fechaIngreso(fechaIngreso)
                .cantidadInicial(req.getCantidad())
                .cantidadDisponible(req.getCantidad())
                .costoUnitario(req.getCostoUnitario().setScale(4, RoundingMode.HALF_UP))
                .estado(EstadoCapaFifo.ACTIVA)
                .usuarioRegistro(usuario)
                .build();
        capa = capaFifoRepository.save(capa);

        if (!seriesNormalizadas.isEmpty()) {
            Long capaId = capa.getId();
            List<EquipoSerie> nuevasSeries = seriesNormalizadas.stream()
                    .map(serie -> EquipoSerie.builder()
                            .empresaId(req.getEmpresaId())
                            .sucursalActualId(req.getSucursalId())
                            .equipoId(req.getEquipoId())
                            .capaFifoId(capaId)
                            .numeroSerie(serie)
                            .estado(EstadoSerie.DISPONIBLE)
                            .facturaCompraId(req.getFacturaId())
                            .fechaIngreso(fechaIngreso)
                            .fechaUltimoMovimiento(fechaIngreso)
                            .build())
                    .toList();
            serieRepository.saveAll(nuevasSeries);
        }

        BigDecimal costoTotal = capa.getCostoUnitario()
                .multiply(BigDecimal.valueOf(req.getCantidad()))
                .setScale(4, RoundingMode.HALF_UP);

        InventarioStock stock = obtenerOCrearStock(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId());
        stock.setCantidadDisponible(stock.getCantidadDisponible() + req.getCantidad());
        stock.setValorTotalFifo(stock.getValorTotalFifo().add(costoTotal).setScale(4, RoundingMode.HALF_UP));
        stock = stockRepository.save(stock);

        KardexMovimiento movimiento = KardexMovimiento.builder()
                .empresaId(req.getEmpresaId())
                .sucursalId(req.getSucursalId())
                .equipoId(req.getEquipoId())
                .facturaId(req.getFacturaId())
                .numeroFactura(req.getNumeroFactura())
                .tipoMovimiento(TipoMovimientoKardex.ENTRADA_FACTURA_COMPRA)
                .cantidad(req.getCantidad())
                .costoUnitarioFifo(capa.getCostoUnitario())
                .costoTotal(costoTotal)
                .saldoCantidadResultante(stock.getCantidadDisponible())
                .valorSaldoResultante(stock.getValorTotalFifo())
                .serialesResumen(seriesNormalizadas.isEmpty() ? null : String.join(", ", seriesNormalizadas))
                .observaciones(req.getObservaciones())
                .usuarioResponsable(usuario)
                .build();

        return kardexRepository.save(movimiento);
    }

    @Transactional(rollbackFor = Exception.class)
    public KardexMovimiento registrarSalidaPorFacturaVenta(SalidaFacturaRequest req) {
        validarDatosBase(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId(), req.getFacturaId(), req.getCantidad());
        Equipo equipo = obtenerEquipoValidado(req.getEquipoId(), req.getEmpresaId());

        InventarioStock stock = stockRepository
                .findByEmpresaIdAndSucursalIdAndEquipoId(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId())
                .orElseThrow(() -> new IllegalStateException("No existe stock disponible para el equipo en la sucursal."));

        if (stock.getCantidadDisponible() < req.getCantidad()) {
            throw new IllegalStateException(
                    String.format("Stock insuficiente para '%s'. Disponible: %d, Solicitado: %d.",
                            equipo.getDescripcion(), stock.getCantidadDisponible(), req.getCantidad()));
        }

        List<String> seriesNormalizadas = normalizarSeries(req.getNumeroSeries());
        if (Boolean.TRUE.equals(equipo.getRequiereSerie()) && seriesNormalizadas.size() != req.getCantidad()) {
            throw new IllegalArgumentException(
                    String.format("El equipo '%s' requiere exactamente %d números de serie para despachar.",
                            equipo.getDescripcion(), req.getCantidad()));
        }
        if (!seriesNormalizadas.isEmpty() && seriesNormalizadas.size() != req.getCantidad()) {
            throw new IllegalArgumentException("La cantidad de números de serie no coincide con la cantidad solicitada.");
        }

        BigDecimal costoTotalSalida;
        if (!seriesNormalizadas.isEmpty()) {
            costoTotalSalida = consumirPorSeries(req, seriesNormalizadas);
        } else {
            costoTotalSalida = consumirFifoEsticto(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId(), req.getCantidad());
        }

        BigDecimal costoUnitarioPromedioFifo = costoTotalSalida
                .divide(BigDecimal.valueOf(req.getCantidad()), 4, RoundingMode.HALF_UP);

        stock.setCantidadDisponible(stock.getCantidadDisponible() - req.getCantidad());
        BigDecimal nuevoValor = stock.getValorTotalFifo().subtract(costoTotalSalida);
        stock.setValorTotalFifo(nuevoValor.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : nuevoValor.setScale(4, RoundingMode.HALF_UP));
        stock = stockRepository.save(stock);

        String usuario = req.getUsuarioResponsable() != null ? req.getUsuarioResponsable() : "SISTEMA";
        KardexMovimiento movimiento = KardexMovimiento.builder()
                .empresaId(req.getEmpresaId())
                .sucursalId(req.getSucursalId())
                .equipoId(req.getEquipoId())
                .facturaId(req.getFacturaId())
                .numeroFactura(req.getNumeroFactura())
                .tipoMovimiento(TipoMovimientoKardex.SALIDA_FACTURA_VENTA)
                .cantidad(req.getCantidad())
                .costoUnitarioFifo(costoUnitarioPromedioFifo)
                .costoTotal(costoTotalSalida)
                .saldoCantidadResultante(stock.getCantidadDisponible())
                .valorSaldoResultante(stock.getValorTotalFifo())
                .serialesResumen(seriesNormalizadas.isEmpty() ? null : String.join(", ", seriesNormalizadas))
                .observaciones(req.getObservaciones())
                .usuarioResponsable(usuario)
                .build();

        return kardexRepository.save(movimiento);
    }

    @Transactional(rollbackFor = Exception.class)
    public KardexMovimiento registrarReversionPorNotaCreditoOAnulacion(ReversionFacturaRequest req) {
        validarDatosBase(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId(), req.getFacturaDocumentoReversionId(), req.getCantidad());
        if (req.getFacturaOrigenId() == null) {
            throw new IllegalArgumentException("Debe indicar el ID de la factura origen a revertir.");
        }

        TipoMovimientoKardex tipo = req.getTipoMovimiento() != null
                ? req.getTipoMovimiento()
                : TipoMovimientoKardex.REVERSION_ANULACION;
        if (tipo != TipoMovimientoKardex.REVERSION_ANULACION && tipo != TipoMovimientoKardex.DEVOLUCION_NOTA_CREDITO) {
            throw new IllegalArgumentException("Tipo de movimiento inválido para reversión.");
        }

        List<KardexMovimiento> movimientosOrigen = kardexRepository.findByFacturaIdAndEmpresaIdOrderByIdAsc(
                req.getFacturaOrigenId(), req.getEmpresaId());
        BigDecimal costoUnitarioReversion = movimientosOrigen.stream()
                .filter(m -> m.getEquipoId().equals(req.getEquipoId()))
                .map(KardexMovimiento::getCostoUnitarioFifo)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        List<String> seriesNormalizadas = normalizarSeries(req.getNumeroSeries());
        if (!seriesNormalizadas.isEmpty()) {
            List<EquipoSerie> series = serieRepository.findByEmpresaIdAndNumeroSerieIn(req.getEmpresaId(), seriesNormalizadas);
            if (series.size() != seriesNormalizadas.size()) {
                throw new ResourceNotFoundException("EquipoSerie", "numeroSeries", String.join(", ", seriesNormalizadas));
            }
            for (EquipoSerie serie : series) {
                if (!req.getFacturaOrigenId().equals(serie.getFacturaVentaId())) {
                    throw new IllegalStateException("El número de serie " + serie.getNumeroSerie() + " no pertenece a la factura origen.");
                }
                serie.setEstado(EstadoSerie.DISPONIBLE);
                serie.setSucursalActualId(req.getSucursalId());
                serie.setFacturaVentaId(null);
                serie.setClienteId(null);
            }
            serieRepository.saveAll(series);
        }

        String usuario = req.getUsuarioResponsable() != null ? req.getUsuarioResponsable() : "SISTEMA";
        InventarioCapaFifo capaReingreso = InventarioCapaFifo.builder()
                .empresaId(req.getEmpresaId())
                .sucursalId(req.getSucursalId())
                .equipoId(req.getEquipoId())
                .facturaId(req.getFacturaDocumentoReversionId())
                .numeroDocumento(req.getNumeroDocumentoReversion())
                .fechaIngreso(LocalDateTime.now())
                .cantidadInicial(req.getCantidad())
                .cantidadDisponible(req.getCantidad())
                .costoUnitario(costoUnitarioReversion.setScale(4, RoundingMode.HALF_UP))
                .estado(EstadoCapaFifo.ACTIVA)
                .usuarioRegistro(usuario)
                .build();
        capaFifoRepository.save(capaReingreso);

        BigDecimal costoTotal = costoUnitarioReversion
                .multiply(BigDecimal.valueOf(req.getCantidad()))
                .setScale(4, RoundingMode.HALF_UP);

        InventarioStock stock = obtenerOCrearStock(req.getEmpresaId(), req.getSucursalId(), req.getEquipoId());
        stock.setCantidadDisponible(stock.getCantidadDisponible() + req.getCantidad());
        stock.setValorTotalFifo(stock.getValorTotalFifo().add(costoTotal).setScale(4, RoundingMode.HALF_UP));
        stock = stockRepository.save(stock);

        KardexMovimiento movimiento = KardexMovimiento.builder()
                .empresaId(req.getEmpresaId())
                .sucursalId(req.getSucursalId())
                .equipoId(req.getEquipoId())
                .facturaId(req.getFacturaDocumentoReversionId())
                .numeroFactura(req.getNumeroDocumentoReversion())
                .tipoMovimiento(tipo)
                .cantidad(req.getCantidad())
                .costoUnitarioFifo(costoUnitarioReversion.setScale(4, RoundingMode.HALF_UP))
                .costoTotal(costoTotal)
                .saldoCantidadResultante(stock.getCantidadDisponible())
                .valorSaldoResultante(stock.getValorTotalFifo())
                .serialesResumen(seriesNormalizadas.isEmpty() ? null : String.join(", ", seriesNormalizadas))
                .observaciones(req.getObservaciones())
                .usuarioResponsable(usuario)
                .build();

        return kardexRepository.save(movimiento);
    }

    private BigDecimal consumirPorSeries(SalidaFacturaRequest req, List<String> seriesNormalizadas) {
        List<EquipoSerie> series = serieRepository.findByEmpresaIdAndNumeroSerieIn(req.getEmpresaId(), seriesNormalizadas);
        if (series.size() != seriesNormalizadas.size()) {
            throw new ResourceNotFoundException("EquipoSerie", "numeroSeries", String.join(", ", seriesNormalizadas));
        }

        Map<Long, Long> conteoPorCapa = new HashMap<>();
        for (EquipoSerie serie : series) {
            if (!serie.getSucursalActualId().equals(req.getSucursalId()) || !serie.getEquipoId().equals(req.getEquipoId())) {
                throw new IllegalStateException("El número de serie " + serie.getNumeroSerie() + " no pertenece al equipo o sucursal.");
            }
            if (serie.getEstado() != EstadoSerie.DISPONIBLE) {
                throw new IllegalStateException("El número de serie " + serie.getNumeroSerie() + " no está DISPONIBLE (estado actual: " + serie.getEstado() + ").");
            }
            serie.setEstado(EstadoSerie.DESPACHADO);
            serie.setFacturaVentaId(req.getFacturaId());
            serie.setClienteId(req.getClienteId());
            conteoPorCapa.merge(serie.getCapaFifoId(), 1L, Long::sum);
        }
        serieRepository.saveAll(series);

        BigDecimal costoTotal = BigDecimal.ZERO;
        for (Map.Entry<Long, Long> entry : conteoPorCapa.entrySet()) {
            InventarioCapaFifo capa = capaFifoRepository.findById(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("InventarioCapaFifo", "id", entry.getKey()));
            int qty = entry.getValue().intValue();
            if (capa.getCantidadDisponible() < qty) {
                throw new IllegalStateException("Inconsistencia de saldo en capa FIFO #" + capa.getId());
            }
            capa.setCantidadDisponible(capa.getCantidadDisponible() - qty);
            if (capa.getCantidadDisponible() == 0) {
                capa.setEstado(EstadoCapaFifo.AGOTADA);
            }
            capaFifoRepository.save(capa);
            costoTotal = costoTotal.add(capa.getCostoUnitario().multiply(BigDecimal.valueOf(qty)));
        }
        return costoTotal.setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal consumirFifoEsticto(Long empresaId, Long sucursalId, Long equipoId, int cantidadSolicitada) {
        List<InventarioCapaFifo> capas = capaFifoRepository.findCapasActivasFifo(empresaId, sucursalId, equipoId);
        int pendiente = cantidadSolicitada;
        BigDecimal costoTotal = BigDecimal.ZERO;

        for (InventarioCapaFifo capa : capas) {
            if (pendiente <= 0) break;
            int disponibleCapa = capa.getCantidadDisponible();
            int consumir = Math.min(pendiente, disponibleCapa);

            capa.setCantidadDisponible(disponibleCapa - consumir);
            if (capa.getCantidadDisponible() == 0) {
                capa.setEstado(EstadoCapaFifo.AGOTADA);
            }
            capaFifoRepository.save(capa);

            costoTotal = costoTotal.add(capa.getCostoUnitario().multiply(BigDecimal.valueOf(consumir)));
            pendiente -= consumir;
        }

        if (pendiente > 0) {
            throw new IllegalStateException("Capas FIFO insuficientes para cubrir la cantidad solicitada.");
        }
        return costoTotal.setScale(4, RoundingMode.HALF_UP);
    }

    private void validarDatosBase(Long empresaId, Long sucursalId, Long equipoId, Long facturaId, Integer cantidad) {
        if (empresaId == null || sucursalId == null || equipoId == null || facturaId == null) {
            throw new IllegalArgumentException("Empresa, sucursal, equipo y factura son obligatorios.");
        }
        if (cantidad == null || cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad del movimiento debe ser mayor a cero.");
        }
    }

    private Equipo obtenerEquipoValidado(Long equipoId, Long empresaId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipo", "id", equipoId));
        if (equipo.getEmpresaId() != null && !equipo.getEmpresaId().equals(empresaId)) {
            throw new IllegalStateException("El equipo no pertenece a la empresa indicada.");
        }
        return equipo;
    }

    private InventarioStock obtenerOCrearStock(Long empresaId, Long sucursalId, Long equipoId) {
        return stockRepository.findByEmpresaIdAndSucursalIdAndEquipoId(empresaId, sucursalId, equipoId)
                .orElseGet(() -> InventarioStock.builder()
                        .empresaId(empresaId)
                        .sucursalId(sucursalId)
                        .equipoId(equipoId)
                        .cantidadDisponible(0)
                        .valorTotalFifo(BigDecimal.ZERO)
                        .stockMinimo(0)
                        .build());
    }

    private List<String> normalizarSeries(List<String> numeroSeries) {
        if (numeroSeries == null || numeroSeries.isEmpty()) {
            return List.of();
        }
        List<String> limpias = numeroSeries.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        Set<String> unicas = new HashSet<>(limpias);
        if (unicas.size() != limpias.size()) {
            throw new IllegalArgumentException("La lista contiene números de serie duplicados.");
        }
        return limpias;
    }

    private List<String> normalizarYValidarSeriesEntrada(Equipo equipo, Long empresaId, int cantidad, List<String> numeroSeries) {
        List<String> limpias = normalizarSeries(numeroSeries);
        if (Boolean.TRUE.equals(equipo.getRequiereSerie()) && limpias.size() != cantidad) {
            throw new IllegalArgumentException(
                    String.format("El equipo '%s' requiere exactamente %d números de serie únicos.", equipo.getDescripcion(), cantidad));
        }
        if (!limpias.isEmpty() && limpias.size() != cantidad) {
            throw new IllegalArgumentException("La cantidad de números de serie no coincide con la cantidad ingresada.");
        }
        for (String serie : limpias) {
            if (serieRepository.existsByEmpresaIdAndNumeroSerie(empresaId, serie)) {
                throw new IllegalStateException("El número de serie '" + serie + "' ya existe registrado en la empresa.");
            }
        }
        return limpias;
    }
}
