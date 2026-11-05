package com.agroenvios.clientes.secondary.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;

    private String description;

    private BigDecimal retailPrice;

    private BigDecimal wholesalePrice;

    private BigDecimal discountPercentage;

    private Integer stockAvailable;

    private Integer wholesaleQuantity;

    // Frescura (la configura el comercio en proveedores): si está activa, stockAvailable es la
    // suma de los tres niveles y el cliente elige uno al agregar al carrito.
    @Column(name = "freshness_enabled")
    private Boolean freshnessEnabled;

    @Column(name = "stock_verde")
    private Integer stockVerde;

    @Column(name = "stock_normal")
    private Integer stockNormal;

    @Column(name = "stock_maduro")
    private Integer stockMaduro;

    private String unit;

    @Column(name = "image_key")
    private String imageKey;

    @Column(name = "thumbnail_key")
    private String thumbnailKey;

    private Boolean active;

    private Boolean available;

    // Comercio dueño del producto (tabla TradeShop vive en el backend de proveedores;
    // el id crudo se usa para armar pedidos que lo referencien)
    @Column(name = "trade_shop_id")
    private Long tradeShopId;

    // Misma columna que tradeShopId, pero como relación de solo lectura para poder
    // mostrar el nombre/logo del comercio en el listado de productos
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "trade_shop_id", insertable = false, updatable = false)
    private TradeShop tradeShop;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id")
    private CategoryProduct category;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}