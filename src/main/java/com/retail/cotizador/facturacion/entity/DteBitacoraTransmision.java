package com.retail.cotizador.facturacion.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Bitácora auditable de transmisiones, contingencias e invalidaciones ante el Ministerio de Hacienda.
 */
@Entity
@Table(
    name = "dte_bitacora_transmision",
    indexes = {
        @Index(name = "idx_dte_bitacora_factura", columnList = "factura_id, fecha_evento")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DteBitacoraTransmision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "factura_id", nullable = false)
    private Long facturaId;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "tipo_evento", nullable = false, length = 40)
    private String tipoEvento; // RECEPCION_DTE, CONTINGENCIA, INVALIDACION

    @Column(name = "codigo_respuesta_mh", length = 30)
    private String codigoRespuestaMh;

    @Column(name = "estado_resultante", length = 30)
    private String estadoResultante;

    @Column(name = "descripcion_mensaje", length = 500)
    private String descripcionMensaje;

    @Lob
    @Column(name = "respuesta_raw_json", columnDefinition = "LONGTEXT")
    private String respuestaRawJson;

    @Column(name = "fecha_evento", nullable = false, updatable = false)
    private LocalDateTime fechaEvento;

    @PrePersist
    public void prePersist() {
        if (this.fechaEvento == null) {
            this.fechaEvento = LocalDateTime.now();
        }
    }
}
