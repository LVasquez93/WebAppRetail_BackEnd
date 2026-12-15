package com.retail.cotizador.inventario.controller;

import com.retail.cotizador.auth.security.UserPrincipal;
import com.retail.cotizador.common.dto.PageResponseDto;
import com.retail.cotizador.inventario.dto.*;
import com.retail.cotizador.inventario.entity.EstadoCapaFifo;
import com.retail.cotizador.inventario.entity.EstadoSerie;
import com.retail.cotizador.inventario.entity.TipoMovimientoKardex;
import com.retail.cotizador.inventario.service.InventarioConsultaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Controlador REST de solo lectura para auditoría y consulta de Inventario FIFO,
 * Kardex inmutable y rastreo de números de serie.
 * Las modificaciones al inventario se ejecutan exclusivamente de forma interna desde el Módulo de Facturación.
 */
@RestController
@RequestMapping("/api/v1/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final InventarioConsultaService consultaService;

    @GetMapping("/stock")
    public ResponseEntity<PageResponseDto<InventarioStockDto>> consultarStock(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long empresaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(defaultValue = "false") boolean soloBajoMinimo,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PageableDefault(page = 0, size = 15) Pageable pageable) {

        Long targetEmpresaId = resolverEmpresaScope(userPrincipal, empresaId);
        Long targetSucursalId = resolverSucursalScope(userPrincipal, sucursalId);

        Page<InventarioStockDto> page = consultaService.consultarStock(
                targetEmpresaId, targetSucursalId, soloBajoMinimo, q, pageable);
        return ResponseEntity.ok(PageResponseDto.from(page));
    }

    @GetMapping("/capas")
    public ResponseEntity<PageResponseDto<InventarioCapaFifoDto>> consultarCapas(
            @RequestParam(required = false) Long empresaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long equipoId,
            @RequestParam(required = false) EstadoCapaFifo estado,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PageableDefault(page = 0, size = 15) Pageable pageable) {

        Long targetEmpresaId = resolverEmpresaScope(userPrincipal, empresaId);
        Long targetSucursalId = resolverSucursalScope(userPrincipal, sucursalId);

        Page<InventarioCapaFifoDto> page = consultaService.consultarCapas(
                targetEmpresaId, targetSucursalId, equipoId, estado, pageable);
        return ResponseEntity.ok(PageResponseDto.from(page));
    }

    @GetMapping("/kardex")
    public ResponseEntity<PageResponseDto<KardexMovimientoDto>> consultarKardex(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long empresaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long equipoId,
            @RequestParam(required = false) TipoMovimientoKardex tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PageableDefault(page = 0, size = 15) Pageable pageable) {

        Long targetEmpresaId = resolverEmpresaScope(userPrincipal, empresaId);
        Long targetSucursalId = resolverSucursalScope(userPrincipal, sucursalId);

        Page<KardexMovimientoDto> page = consultaService.consultarKardex(
                targetEmpresaId, targetSucursalId, equipoId, tipo, desde, hasta, q, pageable);
        return ResponseEntity.ok(PageResponseDto.from(page));
    }

    @GetMapping("/series")
    public ResponseEntity<PageResponseDto<EquipoSerieDto>> consultarSeries(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long empresaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long equipoId,
            @RequestParam(required = false) EstadoSerie estado,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PageableDefault(page = 0, size = 15) Pageable pageable) {

        Long targetEmpresaId = resolverEmpresaScope(userPrincipal, empresaId);
        Long targetSucursalId = resolverSucursalScope(userPrincipal, sucursalId);

        Page<EquipoSerieDto> page = consultaService.consultarSeries(
                targetEmpresaId, targetSucursalId, equipoId, estado, q, pageable);
        return ResponseEntity.ok(PageResponseDto.from(page));
    }

    @GetMapping("/series/{numeroSerie}/historial")
    public ResponseEntity<SerieHistorialDto> consultarHistorialSerie(
            @PathVariable String numeroSerie,
            @RequestParam(required = false) Long empresaId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetEmpresaId = resolverEmpresaScope(userPrincipal, empresaId);
        Long sucursalRestringida = resolverSucursalScope(userPrincipal, null);

        return ResponseEntity.ok(consultaService.consultarHistorialSerie(
                targetEmpresaId, sucursalRestringida, numeroSerie));
    }

    private Long resolverEmpresaScope(UserPrincipal userPrincipal, Long requestedEmpresaId) {
        if (userPrincipal != null && !"ROLE_ADMIN".equals(userPrincipal.getRol())) {
            return userPrincipal.getEmpresaId();
        }
        return requestedEmpresaId;
    }

    private Long resolverSucursalScope(UserPrincipal userPrincipal, Long requestedSucursalId) {
        if (userPrincipal != null &&
                ("ROLE_GERENTE_SUCURSAL".equals(userPrincipal.getRol()) || "ROLE_VENTAS".equals(userPrincipal.getRol()))) {
            return userPrincipal.getSucursalId();
        }
        return requestedSucursalId;
    }
}
