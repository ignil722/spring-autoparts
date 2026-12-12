package ru.mivlgu.terekhov.autoparts.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:shop-test;DB_CLOSE_DELAY=-1",
        "shop.demo=true", "shop.mail-enabled=false"})
@AutoConfigureMockMvc
class ShopIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CatalogService catalog;
    @Autowired CartService cart;
    @Autowired AccountService accounts;
    @Autowired OrderService orders;
    @Autowired ReportService reports;
    @Autowired StockMovementRepository stock;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired PurchaseRepository purchases;
    @Autowired OrderLineRepository orderLines;

    @Test
    void guestCatalogLoginAndRoleBoundaries() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("catalog"));
        mvc.perform(get("/api/v1/products")).andExpect(status().isOk()).andExpect(jsonPath("$[0].sku").exists());
        mvc.perform(get("/api/v1/products/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/cart")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/products").session(login("buyer@autoparts.test", "DemoBuyer!17")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/products").session(login("admin@autoparts.test", "DemoAdmin!17")))
                .andExpect(status().isOk());
        mvc.perform(post("/login").session(new MockHttpSession()).param("username", "buyer@autoparts.test")
                .param("password", "wrong")).andExpect(status().isForbidden());
        var wrong = new MockHttpSession();
        mvc.perform(post("/login").session(wrong).param("_csrf", loginToken(wrong))
                .param("username", "buyer@autoparts.test").param("password", "wrong"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void administratorCreatesChangesStocksAndArchivesProduct() throws Exception {
        MockHttpSession admin = login("admin@autoparts.test", "DemoAdmin!17");
        var form = mvc.perform(get("/admin/products/new").session(admin)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String csrf = token(form);
        var created = mvc.perform(post("/admin/products").session(admin).param("_csrf", csrf)
                        .param("categoryId", String.valueOf(category())).param("sku", "CRUD-01")
                        .param("name", "Датчик").param("description", "Описание датчика")
                        .param("image", "placeholder.png").param("price", "129.50"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        long id = Long.parseLong(created.substring(created.lastIndexOf('/') + 1));
        mvc.perform(post(created).session(admin).param("_csrf", csrf).param("categoryId", String.valueOf(category()))
                        .param("sku", "CRUD-01").param("name", "Датчик температуры").param("description", "Проверка изменения")
                        .param("image", "placeholder.png").param("price", "159.50")).andExpect(status().is3xxRedirection());
        mvc.perform(post(created + "/stock").session(admin).param("_csrf", csrf).param("delta", "7"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/v1/products/" + id)).andExpect(jsonPath("$.stock").value(7))
                .andExpect(jsonPath("$.name").value("Датчик температуры"));
        assertThat(catalog.movements(id)).extracting(MovementView::reason).containsExactly("INITIAL");
        mvc.perform(post(created + "/archive").session(admin).param("_csrf", csrf))
                .andExpect(redirectedUrl("/admin/products"));
        mvc.perform(get("/api/v1/products/" + id)).andExpect(status().isNotFound());
        assertThat(catalog.movements(id)).hasSize(1);
    }

    @Test
    void apiOwnsOrderAndPaysOnlyOnceAfterDecline() throws Exception {
        long userId = accounts.byEmail("buyer@autoparts.test").id();
        long product = fixture("PAY-01", 2);
        cart.change(userId, product, 1, false);
        var buyer = login("buyer@autoparts.test", "DemoBuyer!17");
        var csrf = json.readTree(mvc.perform(get("/api/v1/csrf").session(buyer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String header = csrf.get("headerName").asText();
        String token = csrf.get("token").asText();
        var result = mvc.perform(post("/api/v1/orders").session(buyer).header(header, token))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String uri = result.getHeader("Location");
        assertThat(uri).startsWith("/api/v1/orders/");
        accounts.register(new Registration("Другой покупатель", "other-api@autoparts.test", "TestPassword!17"));
        mvc.perform(get(uri).session(login("other-api@autoparts.test", "TestPassword!17")))
                .andExpect(status().isNotFound());
        mvc.perform(post(uri + "/payment").session(buyer).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"result\":\"invalid\"}"))
                .andExpect(status().isBadRequest());
        for (String action : List.of("decline", "approve", "approve")) {
            mvc.perform(post(uri + "/payment").session(buyer).header(header, token)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"result\":\"" + action + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.outcome").value(action.equals("decline") ? "DECLINED" : "APPROVED"));
        }
        assertThat(catalog.detail(product, false).stock()).isEqualTo(1);
        assertThat(catalog.movements(product)).extracting(MovementView::reason).containsExactly("SALE", "INITIAL");
        mvc.perform(get(uri).session(buyer)).andExpect(jsonPath("$.attempts.length()").value(2));
    }

    @Test
    void twoBuyersCannotSellTheSameLastUnit() throws Exception {
        accounts.register(new Registration("Первый", "race-one@autoparts.test", "TestPassword!17"));
        accounts.register(new Registration("Второй", "race-two@autoparts.test", "TestPassword!17"));
        long first = accounts.byEmail("race-one@autoparts.test").id();
        long second = accounts.byEmail("race-two@autoparts.test").id();
        long product = fixture("RACE-01", 1);
        cart.change(first, product, 1, true);
        cart.change(second, product, 1, true);
        long firstOrder = orders.checkout(first).id();
        long secondOrder = orders.checkout(second).id();

        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var a = workers.submit(() -> payAtStart(start, first, firstOrder));
            var b = workers.submit(() -> payAtStart(start, second, secondOrder));
            start.countDown();
            assertThat(List.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("APPROVED", "UNAVAILABLE");
        } finally {
            workers.shutdownNow();
        }
        assertThat(catalog.detail(product, false).stock()).isZero();
        assertThat(catalog.movements(product)).extracting(MovementView::reason).containsExactly("SALE", "INITIAL");
    }

    @Test
    void reportUsesMoscowDayAndKeepsArchivedBalance() {
        var before = Instant.parse("2022-01-02T20:59:59Z");
        var boundary = Instant.parse("2022-01-02T21:00:00Z");
        var item = products.save(new Product(category(), "DAY-01", "Исторический товар", "Описание",
                "placeholder.png", new BigDecimal("10.00"), 6, true, before.minusSeconds(100)));
        stock.save(new StockMovement(item.id(), null, before.minusSeconds(80), 9, MovementReason.INITIAL));
        long account = accounts.byEmail("buyer@autoparts.test").id();
        var a = purchases.save(new Purchase(account, before, before, PurchaseStatus.PAID, new BigDecimal("10.00")));
        var b = purchases.save(new Purchase(account, boundary, boundary, PurchaseStatus.PAID, new BigDecimal("20.00")));
        orderLines.save(new OrderLine(a.id(), item.id(), item.sku(), item.name(), new BigDecimal("10.00"), 1));
        orderLines.save(new OrderLine(b.id(), item.id(), item.sku(), item.name(), new BigDecimal("10.00"), 2));
        stock.save(new StockMovement(item.id(), a.id(), before, -1, MovementReason.SALE));
        stock.save(new StockMovement(item.id(), b.id(), boundary, -2, MovementReason.SALE));
        catalog.archive(item.id());
        var day = LocalDate.of(2022, 1, 2);
        var report = reports.report(new ReportService.Filters(day, day, day));
        assertThat(report.tables().get(0).rows()).singleElement().satisfies(row -> {
            assertThat(row.sku()).isEqualTo("DAY-01");
            assertThat(row.quantity()).isEqualTo(1);
            assertThat(row.amount()).isEqualByComparingTo("10.00");
        });
        assertThat(report.tables().get(1).rows()).filteredOn(row -> row.sku().equals("DAY-01"))
                .singleElement().satisfies(row -> {
                    assertThat(row.quantity()).isEqualTo(8);
                    assertThat(row.archived()).isTrue();
                });
        assertThat(report.tables().get(3).rows()).isNotEmpty().allMatch(row -> row.quantity() == 0 && !row.archived());
    }

    private String payAtStart(CountDownLatch start, long user, long order) throws InterruptedException {
        start.await();
        return orders.pay(user, order, new PaymentRequest("approve")).outcome();
    }

    private long fixture(String sku, int quantity) {
        long id = catalog.create(new ProductForm(category(), sku, "Тестовый товар " + sku,
                "Запись интеграционного теста", "placeholder.png", BigDecimal.TEN));
        catalog.adjust(id, quantity);
        return id;
    }

    private long category() {
        return categories.findAll().get(0).id();
    }

    private MockHttpSession login(String email, String password) throws Exception {
        var session = new MockHttpSession();
        var request = mvc.perform(post("/login").session(session).param("_csrf", loginToken(session))
                        .param("username", email).param("password", password))
                .andExpect(status().is3xxRedirection()).andReturn().getRequest();
        assertThat(request.getSession(false).getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
        return (MockHttpSession) request.getSession(false);
    }

    private String loginToken(MockHttpSession session) throws Exception {
        return token(mvc.perform(get("/login").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private String token(String html) {
        var matcher = java.util.regex.Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
        assertThat(matcher.find()).describedAs("CSRF field in Thymeleaf form").isTrue();
        return matcher.group(1);
    }
}
