package com.retail.cotizador.empresas.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "empresas")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Empresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 200)
    private String razonSocial;

    @Column(length = 30)
    private String nit;

    @Column(length = 20)
    private String nrc;

    @Column(name = "cod_actividad_economica", length = 10)
    private String codActividadEconomica;

    @Column(name = "desc_actividad_economica", length = 150)
    private String descActividadEconomica;

    @Column(name = "gran_contribuyente")
    @Builder.Default
    private Boolean granContribuyente = false;

    @Column(name = "ambiente_dte", length = 2)
    @Builder.Default
    private String ambienteDte = "00"; // 00 = Pruebas, 01 = Producción

    @Column(length = 50)
    private String telefono;

    @Column(length = 100)
    private String correo;

    @Column(length = 250)
    private String direccion;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String logoBase64;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @PrePersist
    public void prePersist() {
        if (this.fechaCreacion == null) {
            this.fechaCreacion = LocalDateTime.now();
        }
        if (this.activo == null) {
            this.activo = true;
        }
    }
}
