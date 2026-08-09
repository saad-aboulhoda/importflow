package dev.importflow.products;
import dev.importflow.auth.Account;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class ProductWebController {
    private final ProductRepository products;
    public ProductWebController(ProductRepository products) { this.products = products; }
    @GetMapping("/products")
    String products(@AuthenticationPrincipal Account account, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size, @RequestParam(defaultValue="") String q, Model model) {
        model.addAttribute("page",products.find(account.id(),page,size,q));
        model.addAttribute("search",q);
        return "products/list";
    }
}
