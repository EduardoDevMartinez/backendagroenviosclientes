package com.agroenvios.clientes.primary.service;

import com.agroenvios.clientes.primary.dto.envio.CotizacionEnvio;
import com.agroenvios.clientes.primary.dto.pago.ItemPagoDto;
import com.agroenvios.clientes.primary.dto.pago.PreferenciaRequest;
import com.agroenvios.clientes.primary.dto.pago.PreferenciaResponse;
import com.agroenvios.clientes.primary.model.PagoPendiente;
import com.agroenvios.clientes.primary.model.User;
import com.agroenvios.clientes.primary.repository.PagoPendienteRepository;
import com.agroenvios.clientes.primary.repository.UserRepository;
import com.agroenvios.clientes.secondary.model.Product;
import com.agroenvios.clientes.secondary.model.TradeShop;
import com.agroenvios.clientes.secondary.repository.ProductRepository;
import com.agroenvios.clientes.secondary.repository.TradeShopDayRepository;
import com.agroenvios.clientes.secondary.util.DiasDescanso;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Integración con MercadoPago Checkout Pro.
 *
 * Flujo:
 *  1. El frontend envía los ítems del carrito y la dirección seleccionada.
 *  2. Este servicio guarda un PagoPendiente con UUID y llama a la API de MP.
 *  3. Devuelve el init_point y el UUID (referenciaPago) al frontend.
 *  4. El frontend abre el init_point en WebView o navegador externo.
 *  5. MP notifica el resultado del pago vía webhook → PedidoService crea el pedido.
 *
 * Variables de entorno requeridas: MP_ACCESS_TOKEN, MP_WEBHOOK_SECRET
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MercadoPagoService {

    private static final String MP_PREFERENCES_URL = "https://api.mercadopago.com/checkout/preferences";

    @Value("${mp.access.token:}")
    private String accessToken;

    @Value("${mp.webhook.secret:}")
    private String webhookSecret;

    /** Solo para pruebas — poner en false en producción */
    @Value("${mp.webhook.skip-validation:false}")
    private boolean skipWebhookValidation;

    /** Tasa de respaldo cuando no se puede leer la comisión real de MercadoPago */
    @Value("${mp.commission.default-rate:0.045}")
    private BigDecimal comisionMpTasaDefault;

    private final RestTemplate restTemplate;
    private final PagoPendienteRepository pagoPendienteRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final EnvioService envioService;
    private final ProductRepository productRepository;
    private final TradeShopDayRepository tradeShopDayRepository;

    public PreferenciaResponse crearPreferencia(PreferenciaRequest request) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalStateException("MP_ACCESS_TOKEN no está configurado");
        }

        // Obtener usuario autenticado
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

        // Antes de guardar nada ni cobrar: que lo que se va a pagar todavía se pueda surtir
        validarStock(request.getItems());

        // Generar UUID como referencia de pago (external_reference para MP)
        String referenciaPago = UUID.randomUUID().toString();

        // Guardar sesión de pago temporal
        String itemsJson;
        try {
            itemsJson = objectMapper.writeValueAsString(request.getItems());
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al serializar items del carrito", e);
        }

        // Calcular tarifa de envío antes de guardar el pago pendiente
        CotizacionEnvio cotizacion = envioService.cotizar(request.getDireccionId());

        PagoPendiente pagoPendiente = new PagoPendiente();
        pagoPendiente.setId(referenciaPago);
        pagoPendiente.setUser(user);
        pagoPendiente.setItemsJson(itemsJson);
        pagoPendiente.setDireccionId(request.getDireccionId());
        pagoPendiente.setTarifaEnvio(cotizacion.getTarifa());
        pagoPendiente.setEstado("PENDIENTE");
        pagoPendiente.setExpiresAt(LocalDateTime.now().plusHours(24));
        pagoPendienteRepository.save(pagoPendiente);

        // Validar items antes de enviar a MP
        for (ItemPagoDto item : request.getItems()) {
            if (item.getCantidad() <= 0) {
                throw new IllegalArgumentException("Item '" + item.getNombre() + "' tiene cantidad inválida: " + item.getCantidad());
            }
            if (item.getPrecio() <= 0) {
                throw new IllegalArgumentException("Item '" + item.getNombre() + "' tiene precio inválido: " + item.getPrecio());
            }
        }

        // Construir request para MP
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(accessToken);

        List<Map<String, Object>> mpItems = new java.util.ArrayList<>(request.getItems().stream()
                .map(this::toMpItem)
                .toList());

        // Agregar envío como ítem en MercadoPago
        Map<String, Object> envioItem = new HashMap<>();
        envioItem.put("title", "Envío");
        envioItem.put("quantity", 1);
        envioItem.put("unit_price", cotizacion.getTarifa().doubleValue());
        envioItem.put("currency_id", "MXN");
        mpItems.add(envioItem);

        Map<String, String> backUrls = new HashMap<>();
        backUrls.put("success", "agroenvios://pago/exito");
        backUrls.put("failure", "agroenvios://pago/fallo");
        backUrls.put("pending", "agroenvios://pago/pendiente");

        Map<String, Object> body = new HashMap<>();
        body.put("items", mpItems);
        body.put("back_urls", backUrls);
        body.put("external_reference", referenciaPago);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        log.info("Creando preferencia MP para {} ítems, usuario={}, referencia={}",
                mpItems.size(), username, referenciaPago);

        ResponseEntity<Map> response = restTemplate.postForEntity(MP_PREFERENCES_URL, entity, Map.class);

        if (response.getBody() != null) {
            String initPoint = (String) response.getBody().get("init_point");
            String sandboxInitPoint = (String) response.getBody().get("sandbox_init_point");
            if (initPoint != null) {
                log.info("Preferencia creada: referencia={}, envio=${}",
                        referenciaPago, cotizacion.getTarifa());
                return new PreferenciaResponse(initPoint, sandboxInitPoint, referenciaPago,
                        cotizacion.getTarifa(), cotizacion.getDistanciaKm(), cotizacion.getTiempoMinutos());
            }
        }

        throw new RuntimeException("MercadoPago no devolvió un init_point válido");
    }

    /**
     * Valida la firma HMAC-SHA256 del webhook de MercadoPago.
     * Retorna false si la firma es inválida o si MP_WEBHOOK_SECRET no está configurado.
     */
    public boolean validarFirmaWebhook(String xSignature, String xRequestId, String dataId) {
        if (skipWebhookValidation) {
            log.warn("[WEBHOOK] Validación de firma DESACTIVADA — solo para pruebas");
            return true;
        }

        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.error("[WEBHOOK] MP_WEBHOOK_SECRET no configurado — rechazando");
            return false;
        }
        if (xSignature == null || xRequestId == null || dataId == null) {
            log.warn("[WEBHOOK] Parámetros nulos — xSignature={} xRequestId={} dataId={}", xSignature, xRequestId, dataId);
            return false;
        }

        String ts = null;
        String receivedHash = null;
        for (String part : xSignature.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2) {
                if ("ts".equals(kv[0].trim())) ts = kv[1].trim();
                if ("v1".equals(kv[0].trim())) receivedHash = kv[1].trim();
            }
        }

        if (ts == null || receivedHash == null) {
            log.warn("[WEBHOOK] No se pudo parsear ts o v1 del x-signature");
            return false;
        }

        String manifest = "id:" + dataId + ";request-id:" + xRequestId + ";ts:" + ts + ";";
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] secretBytes = webhookSecret.getBytes(StandardCharsets.UTF_8);
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
            String expectedHash = HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
            boolean match = expectedHash.equals(receivedHash);
            if (!match) {
                log.warn("[WEBHOOK] Firma no coincide — manifest='{}', ts={}", manifest, ts);
            }
            return match;
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            log.error("[WEBHOOK] Error HMAC: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Busca un pago en MercadoPago por external_reference (referenciaPago).
     * Devuelve el primer pago encontrado o null si no existe.
     */
    public Map<String, Object> buscarPagoPorReferencia(String referenciaPago) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<Map> response = restTemplate.exchange(
                    "https://api.mercadopago.com/v1/payments/search?external_reference=" + referenciaPago,
                    HttpMethod.GET, entity, Map.class
            );
            if (response.getBody() != null) {
                java.util.List<Map<String, Object>> results =
                        (java.util.List<Map<String, Object>>) response.getBody().get("results");
                if (results != null && !results.isEmpty()) {
                    return results.get(0);
                }
            }
        } catch (HttpStatusCodeException e) {
            log.error("Error al buscar pago por referencia {}: {}", referenciaPago, e.getResponseBodyAsString());
        }
        return null;
    }

    /**
     * Consulta el estado de un pago en MercadoPago por su ID.
     */
    public Map<String, Object> consultarPago(String pagoId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<Map> response = restTemplate.exchange(
                    "https://api.mercadopago.com/v1/payments/" + pagoId,
                    HttpMethod.GET, entity, Map.class
            );
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            log.error("Error al consultar pago {} en MercadoPago: status={}, body={}",
                    pagoId, e.getStatusCode(), e.getResponseBodyAsString());
            throw e;
        }
    }

    /**
     * Obtiene la comisión que MercadoPago cobró por un pago. Intenta leer el monto real
     * desde fee_details (lo que MP realmente retuvo); si la consulta falla o no viene el
     * dato, usa un porcentaje de respaldo configurable sobre el total pagado.
     */
    public BigDecimal obtenerComisionMercadoPago(String pagoId, BigDecimal total) {
        try {
            BigDecimal comisionReal = extraerComisionDeFeeDetails(consultarPago(pagoId));
            if (comisionReal != null) {
                return comisionReal;
            }
        } catch (Exception e) {
            log.warn("No se pudo obtener fee_details de MercadoPago para pagoId={}, usando tasa de respaldo {}: {}",
                    pagoId, comisionMpTasaDefault, e.getMessage());
        }
        return total.multiply(comisionMpTasaDefault).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Lo que Mercado Pago le retuvo al vendedor por este pago. Solo cuentan los cargos que
     * paga el vendedor (fee_payer = collector): los que paga el comprador, como el
     * financiamiento a meses, se le suman a él y no salen de lo que cobran comercio y fletista.
     * Si fee_details no sirve, se deduce de la diferencia entre el monto y el neto recibido.
     * Visible al paquete para poder probarlo sin llamar al API.
     */
    @SuppressWarnings("unchecked")
    BigDecimal extraerComisionDeFeeDetails(Map<String, Object> pago) {
        if (pago == null) {
            return null;
        }

        BigDecimal deFeeDetails = null;
        if (pago.get("fee_details") instanceof List<?> feeDetails) {
            BigDecimal suma = BigDecimal.ZERO;
            for (Object entry : feeDetails) {
                if (entry instanceof Map<?, ?> fee && fee.get("amount") != null
                        && !"payer".equals(fee.get("fee_payer"))) {
                    suma = suma.add(BigDecimal.valueOf(((Number) fee.get("amount")).doubleValue()));
                }
            }
            if (suma.compareTo(BigDecimal.ZERO) > 0) {
                deFeeDetails = suma.setScale(2, RoundingMode.HALF_UP);
            }
        }

        BigDecimal deNeto = null;
        if (pago.get("transaction_amount") instanceof Number monto
                && pago.get("transaction_details") instanceof Map<?, ?> detalle
                && detalle.get("net_received_amount") instanceof Number neto
                && neto.doubleValue() > 0 && neto.doubleValue() < monto.doubleValue()) {
            deNeto = BigDecimal.valueOf(monto.doubleValue()).subtract(BigDecimal.valueOf(neto.doubleValue()))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        if (deFeeDetails != null && deNeto != null && deFeeDetails.subtract(deNeto).abs().compareTo(new BigDecimal("0.02")) > 0) {
            log.warn("Comisión de Mercado Pago: fee_details={} y monto-neto={} no coinciden, se usa fee_details",
                    deFeeDetails, deNeto);
        }
        return deFeeDetails != null ? deFeeDetails : deNeto;
    }

    /**
     * Antes de cobrar, valida contra el stock ACTUAL que cada producto siga disponible en la
     * cantidad pedida. La app limita la cantidad al stock que vio al abrir el catálogo, pero ese
     * dato puede estar viejo (otro cliente compró mientras tanto): sin esta revisión se cobraba
     * un pedido que el comercio ya no podía surtir.
     *
     * Es una revisión previa, no una reserva: si otro cliente paga entre esta validación y la
     * aprobación del pago, el último todavía puede quedarse sin stock.
     *
     * Visible al paquete para poder probarla sin armar todo el flujo de MercadoPago.
     */
    void validarStock(List<ItemPagoDto> items) {
        if (items == null || items.isEmpty()) {
            return;
        }

        // Un mismo producto puede venir en varias líneas del carrito: se suma lo pedido. En
        // productos con frescura la cantidad se agrupa por (producto, nivel), porque cada
        // nivel tiene su propio inventario.
        Map<Long, Double> pedidoPorProducto = new LinkedHashMap<>();
        Map<Long, Map<String, Double>> pedidoPorNivel = new LinkedHashMap<>();
        Map<Long, String> nombrePorProducto = new HashMap<>();
        for (ItemPagoDto item : items) {
            if (item.getProductId() == null) {
                continue; // carritos anteriores a que se guardara la referencia al producto
            }
            pedidoPorProducto.merge(item.getProductId(), item.getCantidad(), Double::sum);
            String nivel = item.getFreshnessLevel() == null ? "" : item.getFreshnessLevel().trim().toUpperCase();
            pedidoPorNivel.computeIfAbsent(item.getProductId(), k -> new LinkedHashMap<>())
                    .merge(nivel, item.getCantidad(), Double::sum);
            nombrePorProducto.putIfAbsent(item.getProductId(), item.getNombre());
        }
        if (pedidoPorProducto.isEmpty()) {
            return;
        }

        Map<Long, Product> productos = productRepository
                .findAllById(pedidoPorProducto.keySet().stream().map(Long::intValue).toList())
                .stream()
                .collect(Collectors.toMap(p -> p.getId().longValue(), p -> p));

        List<String> problemas = new ArrayList<>();
        pedidoPorProducto.forEach((productId, cantidad) -> {
            Product producto = productos.get(productId);
            String nombre = producto != null ? producto.getName() : nombrePorProducto.get(productId);
            int stock = producto != null && producto.getStockAvailable() != null
                    ? producto.getStockAvailable()
                    : 0;

            boolean visible = producto != null
                    && !Boolean.FALSE.equals(producto.getActive())
                    && !Boolean.FALSE.equals(producto.getAvailable())
                    && (producto.getTradeShop() == null || !Boolean.FALSE.equals(producto.getTradeShop().getIsOpen()))
                    && !descansaManana(producto.getTradeShop());
            if (!visible) {
                problemas.add(nombre + " (ya no está disponible)");
            } else if (stock <= 0) {
                problemas.add(nombre + " (agotado)");
            } else if (cantidad > stock) {
                problemas.add(nombre + " (solo quedan " + stock + ")");
            } else if (Boolean.TRUE.equals(producto.getFreshnessEnabled())) {
                // Con frescura, además del total cada nivel pedido debe tener lo suficiente
                pedidoPorNivel.get(productId).forEach((nivel, cantidadNivel) -> {
                    if (nivel.isEmpty()) {
                        return; // carrito de una versión anterior de la app: basta con el total
                    }
                    Integer delNivel = switch (nivel) {
                        case "VERDE" -> producto.getStockVerde();
                        case "NORMAL" -> producto.getStockNormal();
                        case "MADURO" -> producto.getStockMaduro();
                        default -> null;
                    };
                    int disponible = delNivel != null ? delNivel : 0;
                    String etiqueta = nivel.substring(0, 1) + nivel.substring(1).toLowerCase();
                    if (disponible <= 0) {
                        problemas.add(nombre + " (" + etiqueta + " agotado)");
                    } else if (cantidadNivel > disponible) {
                        problemas.add(nombre + " (" + etiqueta + ": solo quedan " + disponible + ")");
                    }
                });
            }
        });

        if (!problemas.isEmpty()) {
            log.warn("Pago rechazado por stock insuficiente: {}", problemas);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Algunos productos ya no tienen stock suficiente: " + String.join(", ", problemas)
                            + ". Ajusta tu carrito e intenta de nuevo.");
        }
    }

    /**
     * Mismo criterio del catálogo: si el comercio descansa mañana, hoy ya no se le pueden hacer
     * pedidos (se entregarían ese día), aunque el producto siga en un carrito armado antes.
     */
    private boolean descansaManana(TradeShop comercio) {
        return comercio != null
                && comercio.getScheduleId() != null
                && tradeShopDayRepository.existsByScheduleIdAndDayAndIsOpenFalse(
                        comercio.getScheduleId(), DiasDescanso.diaDeManana());
    }

    private Map<String, Object> toMpItem(ItemPagoDto item) {
        // MP requires integer quantity — fold cantidad into unit_price as subtotal
        double subtotal = Math.round(item.getCantidad() * item.getPrecio() * 100.0) / 100.0;
        String title = item.getNombre();
        if (item.getCantidad() != Math.floor(item.getCantidad())) {
            title = item.getCantidad() + " x " + item.getNombre();
        }
        Map<String, Object> mpItem = new HashMap<>();
        mpItem.put("title", title);
        mpItem.put("quantity", 1);
        mpItem.put("unit_price", subtotal);
        mpItem.put("currency_id", "MXN");
        return mpItem;
    }
}
