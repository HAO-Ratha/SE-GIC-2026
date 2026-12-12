
package edu.itc.shop.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.InOrder;
import org.mockito.Mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import edu.itc.shop.domain.Money;
import edu.itc.shop.domain.Product;
import edu.itc.shop.repository.ProductRepository;
import edu.itc.shop.testing.ProductBuilder;
import edu.itc.shop.testing.Products;
import edu.itc.shop.web.dto.CreateProduct;
import edu.itc.shop.web.dto.ProductDto;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    ProductRepository repo;

    @Mock
    PriceClient prices;

    private final Clock clock = Clock.fixed(
        Instant.parse("2026-09-25T10:00:00Z"),
        ZoneOffset.UTC
    );

    private ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(repo, prices, clock);
    }

    // Test 1: Create a product successfully
    @Test
    void createFetchesThePriceThenSavesTheProduct() {

        when(prices.currentPrice("KB-01"))
            .thenReturn(Money.of("49.90"));

        when(repo.save(any(Product.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        ProductDto dto = service.create(
            new CreateProduct("KB-01", "Mechanical Keyboard")
        );

        ArgumentCaptor<Product> captor =
            ArgumentCaptor.forClass(Product.class);

        verify(repo).save(captor.capture());

        Product saved = captor.getValue();

        assertThat(saved.sku()).isEqualTo("KB-01");
        assertThat(saved.priceCents()).isEqualTo(4990);
        assertThat(saved.createdAt()).isEqualTo(clock.instant());
        assertThat(dto.priceCents()).isEqualTo(4990);

        InOrder order = inOrder(prices, repo);
        order.verify(prices).currentPrice("KB-01");
        order.verify(repo).save(any(Product.class));
    }

    // Test 2: Do not save when the price API fails
    @Test
    void createDoesNotSaveWhenThePriceApiIsDown() {

        when(prices.currentPrice("KB-01"))
            .thenThrow(new PriceUnavailableException("503"));

        assertThatThrownBy(() ->
            service.create(
                new CreateProduct("KB-01", "Mechanical Keyboard")
            )
        )
            .isInstanceOf(PriceUnavailableException.class)
            .hasMessageContaining("503");

        verify(repo, never()).save(any(Product.class));
    }

    // Test 3: Get an existing product
    @Test
    void getReturnsExistingProduct() {

        Product product = Products.keyboard();

        when(repo.findById(42L))
            .thenReturn(Optional.of(product));

        ProductDto dto = service.get(42L);

        assertThat(dto.sku()).isEqualTo("KB-01");
        assertThat(dto.name()).isEqualTo("Mechanical Keyboard");
        assertThat(dto.priceCents()).isEqualTo(4990);
    }

    // Test 4: Get a product that does not exist
    @Test
    void getThrowsWhenProductDoesNotExist() {

        when(repo.findById(42L))
            .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L))
            .isInstanceOf(ProductNotFoundException.class)
            .hasMessage("Product 42 not found");
    }

    // Test 5: Search products by name
    @Test
    void searchFindsProductsByName() {

        Product keyboard = ProductBuilder.aProduct()
            .withSku("KB-02")
            .withName("Gaming Keyboard")
            .withPriceCents(5990)
            .withStock(5)
            .build();

        when(repo.findByNameContainingIgnoreCase("Keyboard"))
            .thenReturn(List.of(keyboard));

        List<ProductDto> results = service.search("Keyboard");

        assertThat(results)
            .hasSize(1)
            .first()
            .extracting(ProductDto::name)
            .isEqualTo("Gaming Keyboard");
    }

    // Test 6: Prevent removing more stock than available
    @Test
    void restockRejectsRemovingTooManyItems() {

        Product product = ProductBuilder.aProduct()
            .withSku("MS-01")
            .withName("Wireless Mouse")
            .withStock(5)
            .build();

        when(repo.findById(42L))
            .thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.restock(42L, -10))
            .isInstanceOf(InsufficientStockException.class);

        assertThat(product.stock()).isEqualTo(5);

        verify(repo, never()).save(any(Product.class));
        verifyNoInteractions(prices);
    }

    // Test 7: Successfully add stock
    @Test
    void restockAddsStockSuccessfully() {

        Product product = Products.keyboard();

        when(repo.findById(42L))
            .thenReturn(Optional.of(product));

        when(repo.save(any(Product.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        ProductDto dto = service.restock(42L, 5);

        assertThat(dto.stock()).isEqualTo(15);
        verify(repo).save(product);
        verifyNoInteractions(prices);
    }
}
