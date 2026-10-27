package dev.importflow.products;
import java.math.BigDecimal;
public record ProductValues(String sku, String name, BigDecimal price, int stock) { }
