package com.agroenvios.clientes.primary.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

/**
 * La comisión de Mercado Pago que se reparte entre comercio y fletista es solo lo que retuvo
 * al vendedor, no lo que pagó el comprador.
 */
class MercadoPagoServiceComisionTest {

    private final MercadoPagoService service = mock(MercadoPagoService.class, CALLS_REAL_METHODS);

    private static Map<String, Object> fee(String type, String payer, double amount) {
        return Map.of("type", type, "fee_payer", payer, "amount", amount);
    }

    @Test
    void sumaSoloLosCargosDelVendedor() {
        Map<String, Object> pago = Map.of("fee_details", List.of(
                fee("mercadopago_fee", "collector", 30.55),
                fee("financing_fee", "payer", 55.00)));

        assertEquals(new BigDecimal("30.55"), service.extraerComisionDeFeeDetails(pago));
    }

    @Test
    void sinFeeDetailsLaDeduceDelNetoRecibido() {
        Map<String, Object> pago = Map.of(
                "transaction_amount", 639.75,
                "transaction_details", Map.of("net_received_amount", 609.2));

        assertEquals(new BigDecimal("30.55"), service.extraerComisionDeFeeDetails(pago));
    }

    @Test
    void sinDatosDevuelveNuloParaUsarLaTasaDeRespaldo() {
        assertNull(service.extraerComisionDeFeeDetails(Map.of()));
        assertNull(service.extraerComisionDeFeeDetails(null));
    }
}
