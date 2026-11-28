package com.agroenvios.clientes.primary.dto.fiscal;

import com.agroenvios.clientes.primary.model.DatosFiscales;
import com.agroenvios.clientes.primary.model.TipoPersona;

public record DatosFiscalesResponse(String rfc, String nombreFiscal, TipoPersona tipoPersona, String codigoPostal,
                                    String correo, String regimenFiscal) {

    public static DatosFiscalesResponse from(DatosFiscales datos) {
        return new DatosFiscalesResponse(datos.getRfc(), datos.getNombreFiscal(), datos.getTipoPersona(), datos.getCodigoPostal(),
                datos.getCorreo(), datos.getRegimenFiscal());
    }
}
