package dev.importflow.imports;
import dev.importflow.products.ProductValues;
public record ProcessedRecord(long number, ProductValues product, String skuExcerpt, String error) {
    public boolean valid() { return product != null; }
}
