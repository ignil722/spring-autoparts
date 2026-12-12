package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

@ExtendWith(MockitoExtension.class)
class CatalogAndValidationTest {
    @Mock ProductRepository products;
    @Mock CategoryRepository categories;
    @Mock StockMovementRepository stock;
    @Mock CartRepository carts;
    @Mock CartLineRepository lines;
    @Mock CatalogService catalog;

    @Test
    void mapsProductToPublicDto() {
        var product = spy(new Product(3L, "ABC-3", "Щётка", "Описание", "placeholder.png",
                new BigDecimal("12.34"), 8, true, Instant.EPOCH));
        when(product.id()).thenReturn(123L);
        var category = spy(new Category("Автотовары"));
        when(category.id()).thenReturn(3L);
        when(products.findById(123L)).thenReturn(Optional.of(product));
        when(categories.findAll()).thenReturn(List.of(category));
        var service = new CatalogService(products, categories, stock, Clock.systemUTC());

        assertThat(service.detail(123L, false)).isEqualTo(new ProductView(123L, 3L, "Автотовары", "ABC-3",
                "Щётка", "Описание", "placeholder.png", new BigDecimal("12.34"), 8, true));
    }

    @Test
    void refusesCartQuantityAboveStockWithoutWriting() {
        var product = new Product(3L, "ABC-4", "Деталь", "Описание", "placeholder.png",
                BigDecimal.ONE, 1, true, Instant.EPOCH);
        var basket = spy(new Cart(5L));
        when(basket.id()).thenReturn(11L);
        when(carts.lockByUserId(5L)).thenReturn(Optional.of(basket));
        when(catalog.product(7L)).thenReturn(product);

        assertThatThrownBy(() -> new CartService(carts, lines, catalog).change(5L, 7L, 2, true))
                .isInstanceOf(ShopException.class).hasMessageContaining("недоступно");
        verify(lines, never()).save(any(CartLine.class));
    }

    @Test
    void validatesRequestBeforeCallingDomainLogic() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new Registration(" ", "invalid-email", "short")))
                    .extracting(error -> error.getPropertyPath().toString()).containsExactlyInAnyOrder("fullName", "email", "password");
            assertThat(validator.validate(new PaymentRequest("approve"))).isEmpty();
            assertThat(validator.validate(new Quantity(100))).hasSize(1);
        }
    }
}
