package com.shopflow.mcp.tools;

import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.shopflow.mcp.dto.ProductSummaryDto;

@Component
public class CatalogMcpTools {

    private final RestClient catalogClient;
    private static final Logger log = LoggerFactory.getLogger(CatalogMcpTools.class);

    public CatalogMcpTools(@Qualifier("catalogRestClient") RestClient catalogClient) {
        this.catalogClient = catalogClient;
    }

    @McpTool(name = "search_products", description = "Search ShopFlow catalog items by keyword, optional category, and optional max price. Returns up to 5 compact product matches.")
    public List<ProductSummaryDto> searchProducts(
            @McpToolParam(description = "Search keyword such as product name or brand", required = true) String query,
            @McpToolParam(description = "Optional category filter (e.g., Electronics, Apparel)", required = false) String category,
            @McpToolParam(description = "Optional maximum price filter", required = false) BigDecimal maxPrice) {

        log.debug("mcp.tool.start name=search_products query={} category={} maxPrice={}",
                query, category, maxPrice);

        List<ProductSummaryDto> results = catalogClient.get()
                .uri(uriBuilder -> {
                    var b = uriBuilder.path("/api/products/search").queryParam("q", query);
                    if (category != null && !category.isBlank()) {
                        b.queryParam("category", category);
                    }
                    if (maxPrice != null) {
                        b.queryParam("maxPrice", maxPrice);
                    }
                    return b.queryParam("limit", 5).build();
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });

        List<ProductSummaryDto> output = results != null ? results : List.of();

        log.debug("mcp.tool.complete name=search_products resultCount={}", output.size());
        log.trace("mcp.tool.output name=search_products result={}", output);

        return output;
    }

    @McpTool(name = "get_product_details", description = "Fetch exact details and current price for a single product by its SKU or product ID.")
    public ProductSummaryDto getProductDetails(
            @McpToolParam(description = "Exact product SKU (e.g., SKU-WH1000XM5) or product ID", required = true) String skuOrId) {

        return catalogClient.get()
                .uri("/api/products/{skuOrId}", skuOrId)
                .retrieve()
                .body(ProductSummaryDto.class);
    }
}
