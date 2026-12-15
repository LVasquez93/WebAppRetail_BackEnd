package com.retail.cotizador.inventario.service;

import com.retail.cotizador.common.exception.ResourceNotFoundException;
import com.retail.cotizador.equipos.entity.Equipo;
import com.retail.cotizador.equipos.repository.EquipoRepository;
import com.retail.cotizador.inventario.dto.*;
import com.retail.cotizador.inventario.entity.*;
import com.retail.cotizador.inventario.repository.EquipoSerieRepository;
import com.retail.cotizador.inventario.repository.InventarioCapaFifoRepository;
import com.retail.cotizador.inventario.repository.InventarioStockRepository;
import com.retail.cotizador.inventario.repository.KardexMovimientoRepository;
import com.retail.cotizador.sucursales.entity.Sucursal;
import com.retail.cotizador.sucursales.repository.SucursalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servicio de solo lectura para consultar existencias, capas FIFO, Kardex inmutable
 * y hoja de vida de números de serie.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventarioConsultaService {

    private final InventarioStockRepository stockRepository;
    private final InventarioCapaFifoRepository capaFifoRepository;
    private final KardexMovimientoRepository kardexRepository;
    private final EquipoSerieRepository serieRepository;
    private final EquipoRepository equipoRepository;
    private final SucursalRepository sucursalRepository;

    public Page<InventarioStockDto> consultarStock(
            Long empresaId,
            Long sucursalId,
            boolean soloBajoMinimo,
            String q,
            Pageable pageable) {

        Page<InventarioStock> page = stockRepository.filtrarStock(empresaId, sucursalId, soloBajoMinimo, q, pageable);
        Map<Long, Equipo> equiposMap = cargarEquipos(page.getContent().stream().map(InventarioStock::getEquipoId).collect(Collectors.toSet()));
        Map<Long, Sucursal> sucursalesMap = cargarSucursales(page.getContent().stream().map(InventarioStock::getSucursalId).collect(Collectors.toSet()));

        return page.map(s -> {
            Equipo eq = equiposMap.get(s.getEquipoId());
            Sucursal suc = sucursalesMap.get(s.getSucursalId());
            BigDecimal promedio = s.getCantidadDisponible() > 0
                    ? s.getValorTotalFifo().divide(BigDecimal.valueOf(s.getCantidadDisponible()), 4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            return InventarioStockDto.builder()
                    .id(s.getId())
                    .empresaId(s.getEmpresaId())
                    .sucursalId(s.getSucursalId())
                    .sucursalNombre(suc != null ? suc.getNombre() : "Sucursal #" + s.getSucursalId())
                    .equipoId(s.getEquipoId())
                    .equipoDescripcion(eq != null ? eq.getDescripcion() : "Equipo #" + s.getEquipoId())
                    .equipoPartNumber(eq != null ? eq.getPartNumber() : null)
                    .requiereSerie(eq != null && Boolean.TRUE.equals(eq.getRequiereSerie()))
                    .cantidadDisponible(s.getCantidadDisponible())
                    .valorTotalFifo(s.getValorTotalFifo())
                    .costoPromedioFifo(promedio)
                    .stockMinimo(s.getStockMinimo())
                    .bajoMinimo(s.getCantidadDisponible() <= s.getStockMinimo())
                    .fechaActualizacion(s.getFechaActualizacion())
                    .build();
        });
    }

    public Page<InventarioCapaFifoDto> consultarCapas(
            Long empresaId,
            Long sucursalId,
            Long equipoId,
            EstadoCapaFifo estado,
            Pageable pageable) {

        Page<InventarioCapaFifo> page = capaFifoRepository.filtrarCapas(empresaId, sucursalId, equipoId, estado, pageable);
        Map<Long, Equipo> equiposMap = cargarEquipos(page.getContent().stream().map(InventarioCapaFifo::getEquipoId).collect(Collectors.toSet()));
        Map<Long, Sucursal> sucursalesMap = cargarSucursales(page.getContent().stream().map(InventarioCapaFifo::getSucursalId).collect(Collectors.toSet()));

        return page.map(c -> {
            Equipo eq = equiposMap.get(c.getEquipoId());
            Sucursal suc = sucursalesMap.get(c.getSucursalId());
            return InventarioCapaFifoDto.builder()
                    .id(c.getId())
                    .empresaId(c.getEmpresaId())
                    .sucursalId(c.getSucursalId())
                    .sucursalNombre(suc != null ? suc.getNombre() : "Sucursal #" + c.getSucursalId())
                    .equipoId(c.getEquipoId())
                    .equipoDescripcion(eq != null ? eq.getDescripcion() : "Equipo #" + c.getEquipoId())
                    .equipoPartNumber(eq != null ? eq.getPartNumber() : null)
                    .facturaId(c.getFacturaId())
                    .numeroDocumento(c.getNumeroDocumento())
                    .fechaIngreso(c.getFechaIngreso())
                    .cantidadInicial(c.getCantidadInicial())
                    .cantidadDisponible(c.getCantidadDisponible())
                    .costoUnitario(c.getCostoUnitario())
                    .estado(c.getEstado())
                    .usuarioRegistro(c.getUsuarioRegistro())
                    .build();
        });
    }

    public Page<KardexMovimientoDto> consultarKardex(
            Long empresaId,
            Long sucursalId,
            Long equipoId,
            TipoMovimientoKardex tipo,
            LocalDateTime desde,
            LocalDateTime hasta,
            String q,
            Pageable pageable) {

        Page<KardexMovimiento> page = kardexRepository.filtrarKardex(empresaId, sucursalId, equipoId, tipo, desde, hasta, q, pageable);
        Map<Long, Equipo> equiposMap = cargarEquipos(page.getContent().stream().map(KardexMovimiento::getEquipoId).collect(Collectors.toSet()));
        Map<Long, Sucursal> sucursalesMap = cargarSucursales(page.getContent().stream().map(KardexMovimiento::getSucursalId).collect(Collectors.toSet()));

        return page.map(k -> mapKardexDto(k, equiposMap.get(k.getEquipoId()), sucursalesMap.get(k.getSucursalId())));
    }

    public Page<EquipoSerieDto> consultarSeries(
            Long empresaId,
            Long sucursalId,
            Long equipoId,
            EstadoSerie estado,
            String q,
            Pageable pageable) {

        Page<EquipoSerie> page = serieRepository.filtrarSeries(empresaId, sucursalId, equipoId, estado, q, pageable);
        Map<Long, Equipo> equiposMap = cargarEquipos(page.getContent().stream().map(EquipoSerie::getEquipoId).collect(Collectors.toSet()));
        Map<Long, Sucursal> sucursalesMap = cargarSucursales(page.getContent().stream().map(EquipoSerie::getSucursalActualId).collect(Collectors.toSet()));

        return page.map(s -> mapSerieDto(s, equiposMap.get(s.getEquipoId()), sucursalesMap.get(s.getSucursalActualId())));
    }

    public SerieHistorialDto consultarHistorialSerie(Long empresaId, Long sucursalIdRestringida, String numeroSerie) {
        if (empresaId == null) {
            throw new IllegalArgumentException("Debe especificar el contexto de empresa para consultar el historial de serie.");
        }
        EquipoSerie serie = serieRepository.findByEmpresaIdAndNumeroSerie(empresaId, numeroSerie.trim())
                .orElseThrow(() -> new ResourceNotFoundException("EquipoSerie", "numeroSerie", numeroSerie));

        if (sucursalIdRestringida != null && !sucursalIdRestringida.equals(serie.getSucursalActualId())) {
            throw new IllegalStateException("No tiene permiso para consultar un número de serie asignado a otra sucursal.");
        }

        Equipo eq = equipoRepository.findById(serie.getEquipoId()).orElse(null);
        Sucursal suc = sucursalRepository.findById(serie.getSucursalActualId()).orElse(null);
        List<KardexMovimiento> movimientos = kardexRepository.findHistorialPorSerie(empresaId, serie.getNumeroSerie());

        Set<Long> sucIds = movimientos.stream().map(KardexMovimiento::getSucursalId).collect(Collectors.toSet());
        Map<Long, Sucursal> sucMap = cargarSucursales(sucIds);

        List<KardexMovimientoDto> movimientosDto = movimientos.stream()
                .map(k -> mapKardexDto(k, eq, sucMap.get(k.getSucursalId())))
                .toList();

        return SerieHistorialDto.builder()
                .serie(mapSerieDto(serie, eq, suc))
                .movimientos(movimientosDto)
                .build();
    }

    private Map<Long, Equipo> cargarEquipos(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        return equipoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Equipo::getId, Function.identity()));
    }

    private Map<Long, Sucursal> cargarSucursales(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        return sucursalRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Sucursal::getId, Function.identity()));
    }

    private KardexMovimientoDto mapKardexDto(KardexMovimiento k, Equipo eq, Sucursal suc) {
        return KardexMovimientoDto.builder()
                .id(k.getId())
                .empresaId(k.getEmpresaId())
                .sucursalId(k.getSucursalId())
                .sucursalNombre(suc != null ? suc.getNombre() : "Sucursal #" + k.getSucursalId())
                .equipoId(k.getEquipoId())
                .equipoDescripcion(eq != null ? eq.getDescripcion() : "Equipo #" + k.getEquipoId())
                .equipoPartNumber(eq != null ? eq.getPartNumber() : null)
                .facturaId(k.getFacturaId())
                .numeroFactura(k.getNumeroFactura())
                .tipoMovimiento(k.getTipoMovimiento())
                .cantidad(k.getCantidad())
                .costoUnitarioFifo(k.getCostoUnitarioFifo())
                .costoTotal(k.getCostoTotal())
                .saldoCantidadResultante(k.getSaldoCantidadResultante())
                .valorSaldoResultante(k.getValorSaldoResultante())
                .serialesResumen(k.getSerialesResumen())
                .observaciones(k.getObservaciones())
                .usuarioResponsable(k.getUsuarioResponsable())
                .fechaMovimiento(k.getFechaMovimiento())
                .build();
    }

    private EquipoSerieDto mapSerieDto(EquipoSerie s, Equipo eq, Sucursal suc) {
        return EquipoSerieDto.builder()
                .id(s.getId())
                .empresaId(s.getEmpresaId())
                .sucursalActualId(s.getSucursalActualId())
                .sucursalNombre(suc != null ? suc.getNombre() : "Sucursal #" + s.getSucursalActualId())
                .equipoId(s.getEquipoId())
                .equipoDescripcion(eq != null ? eq.getDescripcion() : "Equipo #" + s.getEquipoId())
                .equipoPartNumber(eq != null ? eq.getPartNumber() : null)
                .capaFifoId(s.getCapaFifoId())
                .numeroSerie(s.getNumeroSerie())
                .estado(s.getEstado())
                .facturaCompraId(s.getFacturaCompraId())
                .facturaVentaId(s.getFacturaVentaId())
                .clienteId(s.getClienteId())
                .fechaIngreso(s.getFechaIngreso())
                .fechaUltimoMovimiento(s.getFechaUltimoMovimiento())
                .build();
    }
}
