package edu.itc.shop.domain;

import java.util.List;
import java.util.Optional;

/**
 * Business rules live here, not in the resource class.
 * One instance is shared by all request threads, so the check-then-save methods are synchronized.
 */
public class ProductService {

    private final ProductRepository repo;

    public ProductService(ProductRepository repo) {
        this.repo = repo;
    }

    public List<Product> findAll() {
        return repo.findAll();
    }

    public Optional<Product> findById(long id) {
        return repo.findById(id);
    }

    /** Rule: the SKU must be unique. */
    public synchronized Product create(Product p) {
        repo.findBySku(p.sku()).ifPresent(x -> { throw new DuplicateSkuException(p.sku()); });
        return repo.save(new Product(0, p.name(), p.sku(), p.price(), p.stock(), 0));
    }

    /** Replaces name, sku, price and stock. Empty when the id does not exist. */
    public synchronized Optional<Product> replace(long id, Product p) {
        Optional<Product> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        repo.findBySku(p.sku())
                .filter(other -> other.id() != id)
                .ifPresent(other -> { throw new DuplicateSkuException(p.sku()); });
        return Optional.of(repo.save(
                new Product(id, p.name(), p.sku(), p.price(), p.stock(), existing.get().version())));
    }

    /** Returns true if something was deleted. */
    public boolean delete(long id) {
        return repo.delete(id);
    }

    /** Rule: stock must never go negative. Empty when the id does not exist. */
    public synchronized Optional<Product> adjustStock(long id, int delta) {
        Optional<Product> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        Product cur = existing.get();
        int newStock = cur.stock() + delta;
        if (newStock < 0) {
            throw new InsufficientStockException(cur.id(), cur.stock(), delta);
        }
        return Optional.of(repo.save(
                new Product(cur.id(), cur.name(), cur.sku(), cur.price(), newStock, cur.version())));
    }
}