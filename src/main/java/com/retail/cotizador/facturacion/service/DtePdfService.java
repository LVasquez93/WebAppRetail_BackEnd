package com.retail.cotizador.facturacion.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.retail.cotizador.common.exception.ResourceNotFoundException;
import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.empresas.repository.EmpresaRepository;
import com.retail.cotizador.facturacion.entity.Factura;
import com.retail.cotizador.facturacion.entity.ItemFactura;
import com.retail.cotizador.facturacion.repository.FacturaRepository;
import com.retail.cotizador.sucursales.entity.Sucursal;
import com.retail.cotizador.sucursales.repository.SucursalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

/**
 * Generador de Representación Gráfica Oficial (PDF) para Documentos Tributarios Electrónicos (DTE).
 */
@Service
@RequiredArgsConstructor
public class DtePdfService {

    private final FacturaRepository facturaRepository;
    private final EmpresaRepository empresaRepository;
    private final SucursalRepository sucursalRepository;

    @Transactional(readOnly = true)
    public byte[] generarPdfDte(Long facturaId, Long empresaRestringida, Long sucursalRestringida) {
        Factura factura = facturaRepository.findByIdWithItems(facturaId)
                .orElseThrow(() -> new ResourceNotFoundException("Factura", "id", facturaId));
        if (empresaRestringida != null && !empresaRestringida.equals(factura.getEmpresaId())) {
            throw new IllegalStateException("No tiene permiso para descargar este DTE.");
        }
        if (sucursalRestringida != null && !sucursalRestringida.equals(factura.getSucursalId())) {
            throw new IllegalStateException("No tiene permiso para descargar DTEs de otra sucursal.");
        }

        Empresa empresa = empresaRepository.findById(factura.getEmpresaId()).orElse(null);
        Sucursal sucursal = sucursalRepository.findById(factura.getSucursalId()).orElse(null);

        String html = construirHtmlDte(factura, empresa, sucursal);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Error generando PDF oficial DTE: " + e.getMessage(), e);
        }
    }

    private String construirHtmlDte(Factura f, Empresa emp, Sucursal suc) {
        String ambiente = emp != null && emp.getAmbienteDte() != null ? emp.getAmbienteDte() : "00";
        String qrUrl = String.format(
                "https://admin.factura.gob.sv/consultaPublica?ambiente=%s&amp;codGen=%s&amp;fechaEmi=%s",
                escape(ambiente),
                escape(f.getCodigoGeneracion()),
                f.getFechaEmision().format(DateTimeFormatter.ISO_LOCAL_DATE)
        );
        String simbolo = suc != null && suc.getMonedaSimbolo() != null ? suc.getMonedaSimbolo() : "$";
        String emisorNombre = emp != null ? escape(emp.getRazonSocial() != null ? emp.getRazonSocial() : emp.getNombre()) : "EMISOR";
        String sucursalNombre = suc != null ? escape(suc.getNombre()) : "Sucursal";

        StringBuilder filas = new StringBuilder();
        for (ItemFactura it : f.getItems()) {
            String serialInfo = (it.getSerialesAsignados() != null && !it.getSerialesAsignados().isBlank())
                    ? "<br/><span style='font-size:8pt;color:#555;'>SN: " + escape(it.getSerialesAsignados()) + "</span>"
                    : "";
            filas.append("<tr>")
                    .append("<td style='text-align:center;'>").append(it.getNumeroItem()).append("</td>")
                    .append("<td style='text-align:center;'>").append(it.getCantidad()).append("</td>")
                    .append("<td>").append(escape(it.getDescripcion())).append(serialInfo).append("</td>")
                    .append("<td style='text-align:right;'>").append(simbolo).append(it.getPrecioUnitario()).append("</td>")
                    .append("<td style='text-align:right;'>").append(simbolo).append(it.getVentaGravada()).append("</td>")
                    .append("</tr>");
        }

        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Strict//EN\" \"http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd\">"
                + "<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\"/>"
                + "<style>"
                + "body { font-family: sans-serif; font-size: 9pt; color: #1f2937; margin: 24px; }"
                + ".header { border-bottom: 2px solid #1F3D3D; padding-bottom: 10px; margin-bottom: 14px; }"
                + ".title { font-size: 13pt; font-weight: bold; color: #1F3D3D; }"
                + ".box { border: 1px solid #d1d5db; padding: 8px; margin-bottom: 12px; background: #f9fafb; }"
                + "table { width: 100%; border-collapse: collapse; margin-top: 8px; }"
                + "th { background: #1F3D3D; color: #ffffff; padding: 6px; font-size: 8pt; text-align: left; }"
                + "td { border-bottom: 1px solid #e5e7eb; padding: 6px; vertical-align: top; }"
                + ".totals { margin-top: 12px; width: 45%; margin-left: auto; }"
                + "</style></head><body>"
                + "<div class='header'>"
                + "<div class='title'>DOCUMENTO TRIBUTARIO ELECTRÓNICO — " + escape(f.getTipoDte().getDescripcion()) + "</div>"
                + "<div><strong>Emisor:</strong> " + emisorNombre + " (" + sucursalNombre + ")</div>"
                + "<div><strong>NIT:</strong> " + escape(emp != null ? emp.getNit() : "-")
                + " &nbsp;|&nbsp; <strong>NRC:</strong> " + escape(emp != null ? emp.getNrc() : "-") + "</div>"
                + "</div>"
                + "<div class='box'>"
                + "<div><strong>Código de Generación:</strong> " + escape(f.getCodigoGeneracion()) + "</div>"
                + "<div><strong>Número de Control:</strong> " + escape(f.getNumeroControl()) + "</div>"
                + "<div><strong>Sello de Recepción MH:</strong> " + escape(f.getSelloRecibido() != null ? f.getSelloRecibido() : "PENDIENTE/CONTINGENCIA") + "</div>"
                + "<div><strong>Estado DTE:</strong> " + escape(f.getEstadoDte().name())
                + " &nbsp;|&nbsp; <strong>Fecha:</strong> " + f.getFechaEmision() + " " + f.getHoraEmision() + "</div>"
                + "<div style='font-size:7.5pt;color:#4b5563;margin-top:4px;'><strong>Verificación Pública MH (QR):</strong> " + qrUrl + "</div>"
                + "</div>"
                + "<div class='box'>"
                + "<div><strong>Receptor:</strong> " + escape(f.getReceptorNombre()) + "</div>"
                + "<div><strong>NIT/DUI:</strong> " + escape(f.getReceptorNitDui())
                + " &nbsp;|&nbsp; <strong>NRC:</strong> " + escape(f.getReceptorNrc()) + "</div>"
                + "</div>"
                + "<table><thead><tr><th>#</th><th>Cant.</th><th>Descripción / Seriales</th><th style='text-align:right;'>Precio</th><th style='text-align:right;'>Gravada</th></tr></thead>"
                + "<tbody>" + filas + "</tbody></table>"
                + "<table class='totals'>"
                + "<tr><td><strong>Total Gravada:</strong></td><td style='text-align:right;'>" + simbolo + f.getTotalGravada() + "</td></tr>"
                + "<tr><td><strong>IVA 13%:</strong></td><td style='text-align:right;'>" + simbolo + f.getMontoIva() + "</td></tr>"
                + "<tr><td><strong>IVA Retenido:</strong></td><td style='text-align:right;'>" + simbolo + f.getIvaRetenido() + "</td></tr>"
                + "<tr><td><strong>Total a Pagar:</strong></td><td style='text-align:right;'><strong>" + simbolo + f.getTotalPagar() + "</strong></td></tr>"
                + "</table>"
                + "<div style='margin-top:10px;font-weight:bold;'>Son: " + escape(f.getTotalEnLetras()) + "</div>"
                + "</body></html>";
    }

    private String escape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
