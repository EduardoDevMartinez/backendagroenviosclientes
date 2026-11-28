package com.agroenvios.clientes.primary.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Datos fiscales del cliente para que los comercios le emitan factura. Uno por usuario. */
@Getter
@Setter
@Entity
@Table(name = "datos_fiscales",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id"}))
public class DatosFiscales extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 13)
    private String rfc;

    // Nombre o razón social tal como aparece en la constancia del SAT (obligatorio en CFDI 4.0).
    // Nullable en BD porque los registros previos no lo tienen: el request sí lo exige.
    @Column(name = "nombre_fiscal", length = 300)
    private String nombreFiscal;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_persona", nullable = false, length = 10)
    private TipoPersona tipoPersona;

    @Column(name = "codigo_postal", nullable = false, length = 5)
    private String codigoPostal;

    // Correo al que el comercio manda la factura; puede ser distinto al de la cuenta.
    @Column(nullable = false)
    private String correo;

    // Clave del catálogo del SAT (ej. "612"); ver RegimenFiscal.
    @Column(name = "regimen_fiscal", nullable = false, length = 3)
    private String regimenFiscal;
}
