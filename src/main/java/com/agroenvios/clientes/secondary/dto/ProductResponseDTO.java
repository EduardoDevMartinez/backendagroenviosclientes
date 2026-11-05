package com.agroenvios.clientes.secondary.dto;

import com.agroenvios.clientes.secondary.model.Product;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponseDTO {

    private Integer id;
    private String name;
    private String description;
    private BigDecimal retailPrice;
    private BigDecimal wholesalePrice;
    private BigDecimal discountPercentage;
    private Integer stockAvailable;
    private Integer wholesaleQuantity;
    private Boolean freshnessEnabled;
    private Integer stockVerde;
    private Integer stockNormal;
    private Integer stockMaduro;
    private String unit;
    private String imageUrl;
    private String thumbnailUrl;
    private Boolean active;
    private Boolean available;
    private Integer categoryId;
    private String categoryName;
    private Long tradeShopId;
    private String comercioNombre;
    private String comercioLogoUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ProductResponseDTO from(Product product, String imageUrl, String thumbnailUrl,
                                           String comercioNombre, String comercioLogoUrl) {
        return ProductResponseDTO.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .retailPrice(product.getRetailPrice())
                .wholesalePrice(product.getWholesalePrice())
                .discountPercentage(product.getDiscountPercentage())
                .stockAvailable(product.getStockAvailable())
                .wholesaleQuantity(product.getWholesaleQuantity())
                .freshnessEnabled(Boolean.TRUE.equals(product.getFreshnessEnabled()))
                .stockVerde(product.getStockVerde())
                .stockNormal(product.getStockNormal())
                .stockMaduro(product.getStockMaduro())
                .unit(product.getUnit())
                .imageUrl(imageUrl)
                .thumbnailUrl(thumbnailUrl)
                .active(product.getActive())
                .available(product.getAvailable())
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .tradeShopId(product.getTradeShopId())
                .comercioNombre(comercioNombre)
                .comercioLogoUrl(comercioLogoUrl)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}
