package com.agroenvios.clientes.primary.dto.fiscal;

import com.agroenvios.clientes.primary.model.TipoPersona;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DatosFiscalesRequest {

    @NotBlank(message = "El RFC es obligatorio")
    @Size(max = 13, message = "El RFC no puede exceder 13 caracteres")
    private String rfc;

    @NotBlank(message = "El nombre fiscal es obligatorio")
    @Size(max = 300, message = "El nombre fiscal no puede exceder 300 caracteres")
    private String nombreFiscal;

    @NotNull(message = "El tipo de persona es obligatorio")
    private TipoPersona tipoPersona;

    @NotBlank(message = "El código postal es obligatorio")
    @Pattern(regexp = "\\d{5}", message = "El código postal debe tener 5 dígitos")
    private String codigoPostal;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no es válido")
    @Size(max = 255, message = "El correo no puede exceder 255 caracteres")
    private String correo;

    @NotBlank(message = "El régimen fiscal es obligatorio")
    private String regimenFiscal;
}
