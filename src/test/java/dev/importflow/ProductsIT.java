package dev.importflow;

import dev.importflow.auth.Account;
import dev.importflow.products.ProductRepository;
import dev.importflow.products.ProductValues;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProductsIT extends PostgresIntegrationTest {
    @Autowired ProductRepository products;
    private long owner(String name) { return jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES (?, 'hash') RETURNING id", Long.class, name); }
    @Test void upsertPreservesIdentityAndScopesSkuToTheOwner() {
        long alice = owner("alice"), bob = owner("bob");
        products.upsert(alice, new ProductValues("SKU-1", "Original", new BigDecimal("1.00"), 1));
        var original = products.find(alice, 0, 20, "").items().getFirst();
        products.upsert(alice, new ProductValues("SKU-1", "Updated", new BigDecimal("2.50"), 5));
        products.upsert(bob, new ProductValues("SKU-1", "Bob's", BigDecimal.TEN, 2));
        var updated = products.find(alice, 0, 20, "").items().getFirst();
        assertThat(updated.id()).isEqualTo(original.id());
        assertThat(updated.createdAt()).isEqualTo(original.createdAt());
        assertThat(updated.name()).isEqualTo("Updated");
        assertThat(products.find(alice, 0, 20, "").totalElements()).isEqualTo(1);
        assertThat(products.find(bob, 0, 20, "").items().getFirst().name()).isEqualTo("Bob's");
    }
    @Test void apiFiltersPaginatesAndRejectsUnboundedInput() throws Exception {
        long alice = owner("alice"), bob = owner("bob");
        var principal = new Account(alice, "alice", "hash");
        products.upsert(alice, new ProductValues("KEY-1", "Mechanical Keyboard", BigDecimal.ONE, 1));
        products.upsert(alice, new ProductValues("KEY-2", "Travel Keyboard", BigDecimal.TEN, 2));
        products.upsert(bob, new ProductValues("KEY-3", "Hidden Keyboard", BigDecimal.ONE, 1));
        mvc.perform(get("/api/products").param("q", "keyboard").param("size", "1").with(user(principal)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.items[0].sku").value("KEY-2"));
        mvc.perform(get("/api/products").param("q", "KEY-1").with(user(principal)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        for (String size : new String[]{"0", "101", "not-a-number"}) {
            mvc.perform(get("/api/products").param("size", size).with(user(principal)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        mvc.perform(get("/api/products").param("page", "-1").with(user(principal))).andExpect(status().isBadRequest());
    }
}
