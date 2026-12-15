package com.retail.cotizador.facturacion.dto;

import com.retail.cotizador.facturacion.entity.EstadoDte;
import com.retail.cotizador.facturacion.entity.TipoDte;
import com.retail.cotizador.facturacion.entity.TipoOperacionFacturacion;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FacturaDto {
    private Long id;
    private Long empresaId;
    private Long sucursalId;
    private String sucursalNombre;
    private Long clienteId;
    private Long cotizacionOrigenId;
    private Long facturaRelacionadaId;
    private TipoOperacionFacturacion tipoOperacion;
    private TipoDte tipoDte;
    private String codigoGeneracion;
    private String numeroControl;
    private String selloRecibido;
    private EstadoDte estadoDte;
    private LocalDate fechaEmision;
    private LocalTime horaEmision;
    private Integer condicionOperacion;
    private String receptorNombre;
    private String receptorNitDui;
    private String receptorNrc;
    private String receptorCorreo;
    private BigDecimal totalGravada;
    private BigDecimal totalExenta;
    private BigDecimal totalNoSujeta;
    private BigDecimal montoIva;
    private BigDecimal ivaRetenido;
    private BigDecimal ivaPercibido;
    private BigDecimal totalPagar;
    private String totalEnLetras;
    private String observaciones;
    private String usuarioEmisor;
    private List<ItemFacturaDto> items;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ItemFacturaDto {
        private Long id;
        private Long equipoId;
        private Integer numeroItem;
        private String descripcion;
        private String partNumber;
        private Integer cantidad;
        private BigDecimal precioUnitario;
        private BigDecimal descuento;
        private BigDecimal ventaGravada;
        private BigDecimal ventaExenta;
        private BigDecimal ventaNoSujeta;
        private String serialesAsignados;
    }
}
