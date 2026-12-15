package com.retail.cotizador.clientes.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "clientes")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String razonSocial;

    @Column(length = 200)
    private String nombreComercial;

    @Column(length = 150)
    private String contactoPrincipal;

    @Column(length = 50)
    private String telefono;

    @Column(length = 100)
    private String correo;

    @Column(length = 255)
    private String direccion;

    @Column(length = 20)
    private String nit;

    @Column(length = 15)
    private String dui;

    @Column(length = 20)
    private String nrc;

    @Column(name = "cod_actividad_economica", length = 10)
    private String codActividadEconomica;

    @Column(name = "desc_actividad_economica", length = 150)
    private String descActividadEconomica;

    @Column(name = "departamento_codigo", length = 2)
    private String departamentoCodigo;

    @Column(name = "municipio_codigo", length = 2)
    private String municipioCodigo;

    @Column(name = "empresa_id")
    private Long empresaId;

    @Column(name = "sucursal_id")
    private Long sucursalId;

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
