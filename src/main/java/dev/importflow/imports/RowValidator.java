package dev.importflow.imports;

import dev.importflow.products.ProductValues;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.ArrayList;

@Component
public class RowValidator {
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");
    public ProcessedRecord validate(CSVRecord row) {
        String sku = row.get("sku").strip(), name = row.get("name").strip();
        String priceText = row.get("price").strip(), stockText = row.get("stock").strip();
        var errors = new ArrayList<String>(4);
        validateText(sku, "sku", 100, errors);
        validateText(name, "name", 255, errors);
        BigDecimal price = null;
        if (priceText.length() > 32 || !priceText.matches("[0-9]+(?:\\.[0-9]{1,2})?")) {
            errors.add("price must be a nonnegative decimal with at most two decimal places (max 32 characters)");
        } else {
            price = new BigDecimal(priceText);
            if (price.compareTo(MAX_PRICE) > 0) { errors.add("price must be at most 9999999999.99"); }
        }
        int stock = 0;
        try {
            if (stockText.length() > 32 || !stockText.matches("[0-9]+")) { throw new NumberFormatException(); }
            stock = Integer.parseInt(stockText);
        } catch (NumberFormatException invalid) { errors.add("stock must be an integer between 0 and 2147483647 (max 32 characters)"); }
        String excerpt = sku.replace("\0", "");
        excerpt = excerpt.substring(0, excerpt.offsetByCodePoints(0, Math.min(100, excerpt.codePointCount(0, excerpt.length()))));
        if (!errors.isEmpty()) { return new ProcessedRecord(row.getRecordNumber(), null, excerpt, String.join("; ", errors)); }
        return new ProcessedRecord(row.getRecordNumber(), new ProductValues(sku, name, price.setScale(2), stock), excerpt, null);
    }
    private static void validateText(String value, String field, int max, ArrayList<String> errors) {
        if (value.isEmpty()) { errors.add(field + " must not be empty after trimming"); }
        if (value.codePointCount(0, value.length()) > max) { errors.add(field + " must contain at most " + max + " characters"); }
        if (value.indexOf('\0') >= 0) { errors.add(field + " must not contain NUL characters"); }
    }
}
