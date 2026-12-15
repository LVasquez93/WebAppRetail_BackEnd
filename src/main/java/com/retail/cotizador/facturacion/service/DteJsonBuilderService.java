package com.retail.cotizador.facturacion.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.facturacion.entity.Factura;
import com.retail.cotizador.facturacion.entity.ItemFactura;
import com.retail.cotizador.facturacion.entity.TipoDte;
import com.retail.cotizador.sucursales.entity.Sucursal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Construye el payload JSON oficial de Documento Tributario Electrónico (DTE)
 * conforme al esquema vigente del Ministerio de Hacienda de El Salvador.
 */
@Service
@RequiredArgsConstructor
public class DteJsonBuilderService {

    private final ObjectMapper objectMapper;

    public String construirJsonDte(Factura factura, Empresa empresa, Sucursal sucursal) {
        try {
            Map<String, Object> dte = new LinkedHashMap<>();

            // 1. Identificación
            Map<String, Object> identificacion = new LinkedHashMap<>();
            identificacion.put("version", factura.getTipoDte() == TipoDte.CCF_03 ? 3 : 1);
            identificacion.put("ambiente", empresa.getAmbienteDte() != null ? empresa.getAmbienteDte() : "00");
            identificacion.put("tipoDte", factura.getTipoDte().getCodigoMh());
            identificacion.put("numeroControl", factura.getNumeroControl());
            identificacion.put("codigoGeneracion", factura.getCodigoGeneracion());
            identificacion.put("tipoModelo", 1); // Modelo previo
            identificacion.put("tipoOperacion", 1); // Transmisión normal
            identificacion.put("fecEmi", factura.getFechaEmision().format(DateTimeFormatter.ISO_LOCAL_DATE));
            identificacion.put("horEmi", factura.getHoraEmision().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
            identificacion.put("tipoMoneda", sucursal.getMonedaCodigo() != null ? sucursal.getMonedaCodigo() : "USD");
            dte.put("identificacion", identificacion);

            // 2. Emisor
            Map<String, Object> emisor = new LinkedHashMap<>();
            emisor.put("nit", empresa.getNit());
            emisor.put("nrc", empresa.getNrc());
            emisor.put("nombre", empresa.getRazonSocial() != null ? empresa.getRazonSocial() : empresa.getNombre());
            emisor.put("codActividad", empresa.getCodActividadEconomica());
            emisor.put("descActividad", empresa.getDescActividadEconomica());
            emisor.put("nombreComercial", sucursal.getNombreComercial() != null ? sucursal.getNombreComercial() : sucursal.getNombre());
            emisor.put("tipoEstablecimiento", sucursal.getTipoEstablecimiento() != null ? sucursal.getTipoEstablecimiento() : "02");
            emisor.put("codEstableMH", sucursal.getCodEstableMh());
            emisor.put("codPuntoVentaMH", sucursal.getCodPuntoVentaMh());
            emisor.put("telefono", sucursal.getTelefono());
            emisor.put("correo", sucursal.getCorreo());
            emisor.put("direccion", Map.of(
                    "departamento", sucursal.getDepartamentoCodigo() != null ? sucursal.getDepartamentoCodigo() : "06",
                    "municipio", sucursal.getMunicipioCodigo() != null ? sucursal.getMunicipioCodigo() : "14",
                    "complemento", sucursal.getDireccion() != null ? sucursal.getDireccion() : "San Salvador"
            ));
            dte.put("emisor", emisor);

            // 3. Receptor
            Map<String, Object> receptor = new LinkedHashMap<>();
            receptor.put("nombre", factura.getReceptorNombre());
            receptor.put("nrc", factura.getReceptorNrc());
            receptor.put("nit", factura.getReceptorNitDui());
            receptor.put("correo", factura.getReceptorCorreo());
            dte.put("receptor", receptor);

            // 4. Cuerpo del Documento
            List<Map<String, Object>> cuerpo = new ArrayList<>();
            for (ItemFactura item : factura.getItems()) {
                Map<String, Object> linea = new LinkedHashMap<>();
                linea.put("numItem", item.getNumeroItem());
                linea.put("tipoItem", 1); // Bienes
                linea.put("cantidad", item.getCantidad());
                linea.put("codigo", item.getPartNumber());
                linea.put("uniMedida", 59); // Unidad
                linea.put("descripcion", item.getDescripcion());
                linea.put("precioUni", item.getPrecioUnitario());
                linea.put("montoDescu", item.getDescuento());
                linea.put("ventaNoSuj", item.getVentaNoSujeta());
                linea.put("ventaExenta", item.getVentaExenta());
                linea.put("ventaGravada", item.getVentaGravada());
                linea.put("tributos", factura.getTipoDte() == TipoDte.CCF_03 ? List.of("20") : null);
                cuerpo.add(linea);
            }
            dte.put("cuerpoDocumento", cuerpo);

            // 5. Resumen
            Map<String, Object> resumen = new LinkedHashMap<>();
            resumen.put("totalNoSuj", factura.getTotalNoSujeta());
            resumen.put("totalExenta", factura.getTotalExenta());
            resumen.put("totalGravada", factura.getTotalGravada());
            resumen.put("subTotalVentas", factura.getTotalGravada().add(factura.getTotalExenta()).add(factura.getTotalNoSujeta()));
            resumen.put("ivaRete1", factura.getIvaRetenido());
            resumen.put("ivaPerci1", factura.getIvaPercibido());
            resumen.put("montoTotalOperacion", factura.getTotalPagar());
            resumen.put("totalPagar", factura.getTotalPagar());
            resumen.put("totalLetras", factura.getTotalEnLetras());
            resumen.put("condicionOperacion", factura.getCondicionOperacion());
            resumen.put("tributos", List.of(Map.of(
                    "codigo", "20",
                    "descripcion", "Impuesto al Valor Agregado 13%",
                    "valor", factura.getMontoIva()
            )));
            dte.put("resumen", resumen);

            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(dte);
        } catch (Exception e) {
            throw new IllegalStateException("Error construyendo JSON oficial DTE: " + e.getMessage(), e);
        }
    }
}
