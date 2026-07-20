package dev.importflow.products;

import dev.importflow.auth.Account;
import dev.importflow.shared.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductRepository products;
    public ProductController(ProductRepository products) { this.products = products; }
    @GetMapping
    public Page<Product> products(@AuthenticationPrincipal Account account,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(required=false) String q) {
        return products.find(account.id(), page, size, q);
    }
}
