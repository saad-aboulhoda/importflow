package dev.importflow.products;

import dev.importflow.shared.ApiException;
import dev.importflow.shared.Page;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {
    private final JdbcClient jdbc;
    public ProductRepository(JdbcClient jdbc) { this.jdbc = jdbc; }
    public Page<Product> find(long owner, int page, int size, String search) {
        long offset = Page.offset(page, size);
        String query = search == null ? "" : search.strip();
        if (query.length() > 255) { throw ApiException.badRequest("Search must contain at most 255 characters"); }
        String predicate = " FROM products WHERE user_id = :owner AND (:q = '' OR strpos(lower(sku),lower(:q)) > 0 OR strpos(lower(name),lower(:q)) > 0)";
        var items = jdbc.sql("SELECT *" + predicate + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("owner", owner).param("q", query).param("size", size).param("offset", offset)
                .query((rs, row) -> new Product(rs.getLong("id"), rs.getString("sku"), rs.getString("name"),
                        rs.getBigDecimal("price"), rs.getInt("stock"), rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant())).list();
        long total = jdbc.sql("SELECT count(*)" + predicate).param("owner", owner).param("q", query).query(Long.class).single();
        return new Page<>(items, page, size, total);
    }
    public void upsert(long owner, ProductValues product) {
        jdbc.sql("""
                INSERT INTO products(user_id,sku,name,price,stock) VALUES (:owner,:sku,:name,:price,:stock)
                ON CONFLICT (user_id,sku) DO UPDATE SET name=excluded.name,price=excluded.price,stock=excluded.stock,updated_at=clock_timestamp()
                """)
                .param("owner", owner).param("sku", product.sku()).param("name", product.name())
                .param("price", product.price()).param("stock", product.stock()).update();
    }
}
