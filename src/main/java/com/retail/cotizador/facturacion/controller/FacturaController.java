package com.retail.cotizador.facturacion.controller;

import com.retail.cotizador.auth.security.UserPrincipal;
import com.retail.cotizador.common.dto.PageResponseDto;
import com.retail.cotizador.facturacion.dto.*;
import com.retail.cotizador.facturacion.entity.EstadoDte;
import com.retail.cotizador.facturacion.entity.TipoDte;
import com.retail.cotizador.facturacion.service.DtePdfService;
import com.retail.cotizador.facturacion.service.FacturacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/facturas")
@RequiredArgsConstructor
public class FacturaController {

    private final FacturacionService facturacionService;
    private final DtePdfService dtePdfService;

    @GetMapping
    public ResponseEntity<PageResponseDto<FacturaDto>> listarFacturas(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long empresaId,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) TipoDte tipoDte,
            @RequestParam(required = false) EstadoDte estadoDte,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PageableDefault(page = 0, size = 15) Pageable pageable) {

        Long targetEmpresaId = resolverEmpresaScope(userPrincipal, empresaId);
        Long targetSucursalId = resolverSucursalScope(userPrincipal, sucursalId);

        Page<FacturaDto> page = facturacionService.consultarFacturas(
                targetEmpresaId, targetSucursalId, tipoDte, estadoDte, desde, hasta, q, pageable);
        return ResponseEntity.ok(PageResponseDto.from(page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FacturaDto> obtenerPorId(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long empresaRestringida = resolverEmpresaScope(userPrincipal, null);
        Long sucursalRestringida = resolverSucursalScope(userPrincipal, null);
        return ResponseEntity.ok(facturacionService.obtenerPorId(id, empresaRestringida, sucursalRestringida));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> descargarPdfDte(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long empresaRestringida = resolverEmpresaScope(userPrincipal, null);
        Long sucursalRestringida = resolverSucursalScope(userPrincipal, null);
        byte[] pdf = dtePdfService.generarPdfDte(id, empresaRestringida, sucursalRestringida);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"DTE-" + id + ".pdf\"");
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }

    @GetMapping("/{id}/json")
    public ResponseEntity<String> descargarJsonDte(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long empresaRestringida = resolverEmpresaScope(userPrincipal, null);
        Long sucursalRestringida = resolverSucursalScope(userPrincipal, null);
        String json = facturacionService.obtenerJsonDte(id, empresaRestringida, sucursalRestringida);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"DTE-" + id + ".json\"");
        return new ResponseEntity<>(json, headers, HttpStatus.OK);
    }

    @PostMapping("/venta")
    public ResponseEntity<FacturaDto> emitirVenta(
            @RequestBody FacturaVentaRequestDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal != null) {
            if (!"ROLE_ADMIN".equals(userPrincipal.getRol())) {
                request.setEmpresaId(userPrincipal.getEmpresaId());
            }
            if ("ROLE_GERENTE_SUCURSAL".equals(userPrincipal.getRol()) || "ROLE_VENTAS".equals(userPrincipal.getRol())) {
                request.setSucursalId(userPrincipal.getSucursalId());
            }
        }
        String emisor = userPrincipal != null ? userPrincipal.getUsername() : "SISTEMA";
        return ResponseEntity.status(HttpStatus.CREATED).body(facturacionService.emitirVenta(request, emisor));
    }

    @PostMapping("/compra")
    public ResponseEntity<FacturaDto> registrarCompra(
            @RequestBody FacturaCompraRequestDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal != null) {
            if (!"ROLE_ADMIN".equals(userPrincipal.getRol())) {
                request.setEmpresaId(userPrincipal.getEmpresaId());
            }
            if ("ROLE_GERENTE_SUCURSAL".equals(userPrincipal.getRol())) {
                request.setSucursalId(userPrincipal.getSucursalId());
            }
        }
        String emisor = userPrincipal != null ? userPrincipal.getUsername() : "SISTEMA";
        return ResponseEntity.status(HttpStatus.CREATED).body(facturacionService.registrarCompra(request, emisor));
    }

    @PostMapping("/{id}/nota-credito")
    public ResponseEntity<FacturaDto> emitirNotaCredito(
            @PathVariable Long id,
            @RequestBody NotaCreditoRequestDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long empresaRestringida = resolverEmpresaScope(userPrincipal, null);
        String emisor = userPrincipal != null ? userPrincipal.getUsername() : "SISTEMA";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(facturacionService.emitirNotaCredito(id, request, empresaRestringida, emisor));
    }

    @PostMapping("/{id}/invalidar")
    public ResponseEntity<FacturaDto> invalidarDte(
            @PathVariable Long id,
            @RequestBody(required = false) InvalidacionDteRequestDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long empresaRestringida = resolverEmpresaScope(userPrincipal, null);
        String emisor = userPrincipal != null ? userPrincipal.getUsername() : "SISTEMA";
        return ResponseEntity.ok(facturacionService.invalidarDte(id, request, empresaRestringida, emisor));
    }

    @PostMapping("/{id}/reintentar-mh")
    public ResponseEntity<FacturaDto> reintentarMh(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long empresaRestringida = resolverEmpresaScope(userPrincipal, null);
        return ResponseEntity.ok(facturacionService.reintentarTransmisionContingencia(id, empresaRestringida));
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
