package dev.importflow.products;
import java.math.BigDecimal;
import java.time.Instant;
public record Product(long id, String sku, String name, BigDecimal price, int stock, Instant createdAt, Instant updatedAt) { }
