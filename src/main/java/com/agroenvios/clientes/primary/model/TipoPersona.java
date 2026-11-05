package com.agroenvios.clientes.primary.model;

import java.util.regex.Pattern;

/** Tipo de persona ante el SAT. Cada uno trae su forma de RFC y sus regímenes fiscales posibles. */
public enum TipoPersona {
    FISICA("^[A-ZÑ&]{4}\\d{6}[A-Z0-9]{3}$", "El RFC de persona física debe tener 13 caracteres"),
    MORAL("^[A-ZÑ&]{3}\\d{6}[A-Z0-9]{3}$", "El RFC de persona moral debe tener 12 caracteres");

    private final Pattern rfc;
    private final String mensajeRfc;

    TipoPersona(String rfc, String mensajeRfc) {
        this.rfc = Pattern.compile(rfc);
        this.mensajeRfc = mensajeRfc;
    }

    public boolean rfcValido(String valor) {
        return valor != null && rfc.matcher(valor).matches();
    }

    public String mensajeRfc() {
        return mensajeRfc;
    }
}
