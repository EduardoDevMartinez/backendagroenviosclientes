package com.agroenvios.clientes.primary.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Régimen fiscal del catálogo c_RegimenFiscal del SAT (CFDI 4.0), con los tipos de persona a los
 * que aplica. La app tiene la misma lista para llenar el select — si se cambia aquí, cambiarla
 * también en services/datosFiscalesService.ts.
 */
public enum RegimenFiscal {
    GENERAL_LEY_PERSONAS_MORALES("601", "General de Ley Personas Morales", false, true),
    PERSONAS_MORALES_NO_LUCRATIVAS("603", "Personas Morales con Fines no Lucrativos", false, true),
    SUELDOS_Y_SALARIOS("605", "Sueldos y Salarios e Ingresos Asimilados a Salarios", true, false),
    ARRENDAMIENTO("606", "Arrendamiento", true, false),
    ENAJENACION_O_ADQUISICION_DE_BIENES("607", "Régimen de Enajenación o Adquisición de Bienes", true, false),
    DEMAS_INGRESOS("608", "Demás ingresos", true, false),
    RESIDENTES_EN_EL_EXTRANJERO("610", "Residentes en el Extranjero sin Establecimiento Permanente en México", true, true),
    INGRESOS_POR_DIVIDENDOS("611", "Ingresos por Dividendos (socios y accionistas)", true, false),
    ACTIVIDADES_EMPRESARIALES_Y_PROFESIONALES("612", "Personas Físicas con Actividades Empresariales y Profesionales", true, false),
    INGRESOS_POR_INTERESES("614", "Ingresos por intereses", true, false),
    OBTENCION_DE_PREMIOS("615", "Régimen de los ingresos por obtención de premios", true, false),
    SIN_OBLIGACIONES_FISCALES("616", "Sin obligaciones fiscales", true, false),
    COOPERATIVAS_QUE_DIFIEREN_INGRESOS("620", "Sociedades Cooperativas de Producción que optan por diferir sus ingresos", false, true),
    INCORPORACION_FISCAL("621", "Incorporación Fiscal", true, false),
    ACTIVIDADES_AGRICOLAS_GANADERAS_SILVICOLAS_Y_PESQUERAS("622", "Actividades Agrícolas, Ganaderas, Silvícolas y Pesqueras", true, true),
    OPCIONAL_PARA_GRUPOS_DE_SOCIEDADES("623", "Opcional para Grupos de Sociedades", false, true),
    COORDINADOS("624", "Coordinados", false, true),
    PLATAFORMAS_TECNOLOGICAS("625", "Actividades Empresariales con ingresos a través de Plataformas Tecnológicas", true, false),
    SIMPLIFICADO_DE_CONFIANZA("626", "Régimen Simplificado de Confianza", true, true);

    private final String clave;
    private final String descripcion;
    private final boolean fisica;
    private final boolean moral;

    RegimenFiscal(String clave, String descripcion, boolean fisica, boolean moral) {
        this.clave = clave;
        this.descripcion = descripcion;
        this.fisica = fisica;
        this.moral = moral;
    }

    public String clave() {
        return clave;
    }

    public String descripcion() {
        return descripcion;
    }

    public boolean aplicaA(TipoPersona tipo) {
        return tipo == TipoPersona.FISICA ? fisica : moral;
    }

    public static Optional<RegimenFiscal> porClave(String clave) {
        return Arrays.stream(values()).filter(r -> r.clave.equals(clave)).findFirst();
    }
}
