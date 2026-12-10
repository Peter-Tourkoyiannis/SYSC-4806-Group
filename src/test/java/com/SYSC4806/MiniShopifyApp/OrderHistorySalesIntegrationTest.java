package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.controller.CheckoutController;
import com.SYSC4806.MiniShopifyApp.controller.MerchantShopController;
import com.SYSC4806.MiniShopifyApp.model.*;
import com.SYSC4806.MiniShopifyApp.repository.*;
import com.SYSC4806.MiniShopifyApp.service.CheckoutService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderHistorySalesIntegrationTest {
    @Autowired private UserRepository userRepository;
    @Autowired private MerchantRepository merchantRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private CheckoutService checkoutService;
    @Autowired private CheckoutController checkoutController;
    @Autowired private MerchantShopController merchantShopController;
    @Autowired private EntityManager entityManager;

    private User alice, bob;
    private Shop shopA, shopB;
    private Product productA, productB;
    private Long aliceOrderId, bobOrderId;

    @BeforeEach
    void setUp() {
        alice = createUser("m3-alice", User.Role.CUSTOMER);
        bob = createUser("m3-bob", User.Role.CUSTOMER);
        shopA = createShop("m3-owner-a", "Shop A");
        shopB = createShop("m3-owner-b", "Shop B");
        productA = createProduct(shopA, "Product A", 20.0);
        productB = createProduct(shopB, "Product B", 30.0);

        aliceOrderId = checkoutService.checkoutCart(Map.of(productA.getId(), 2, productB.getId(), 1), alice).getId();
        bobOrderId = checkoutService.checkoutCart(Map.of(productA.getId(), 1), bob).getId();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void customerHistoryContainsOnlyTheirOwnOrders() {
        List<Order> aliceOrders = orderRepository.findByUser(alice);
        assertEquals(1, aliceOrders.size());
        assertEquals(aliceOrderId, aliceOrders.get(0).getId());
        assertEquals(bobOrderId, orderRepository.findByUser(bob).get(0).getId());

        ExtendedModelMap model = new ExtendedModelMap();
        assertEquals("my-orders", checkoutController.showOrderHistory(model, auth("m3-alice")));
        List<?> history = (List<?>) model.get("orderHistory");
        assertEquals(1, history.size());
        assertEquals(aliceOrderId, ((Order) history.get(0)).getId());
    }

    @Test
    void onlyPurchaserCanAccessOrderDetailsAndConfirmation() {
        ExtendedModelMap model = new ExtendedModelMap();
        assertEquals("order-detail", checkoutController.showOrderDetail(aliceOrderId, model, auth("m3-alice")));
        assertEquals(2, ((Order) model.get("order")).getOrderItems().size());
        assertThrows(AccessDeniedException.class,
                () -> checkoutController.showOrderDetail(aliceOrderId, new ExtendedModelMap(), auth("m3-bob")));
        assertThrows(AccessDeniedException.class,
                () -> checkoutController.showOrder(aliceOrderId, new ExtendedModelMap(), auth("m3-bob")));
        Long legacyId = orderRepository.saveAndFlush(new Order()).getId();
        assertThrows(AccessDeniedException.class,
                () -> checkoutController.showOrder(legacyId, new ExtendedModelMap(), auth("m3-alice")));
    }

    @Test
    void merchantSalesUseOnlyTheirShopAndHistoricalPrices() {
        // Later price edits must not change revenue from earlier purchases.
        Product edited = productRepository.findById(productA.getId()).orElseThrow();
        edited.setPrice(99.0);
        productRepository.saveAndFlush(edited);
        assertEquals(2, orderItemRepository.findByProduct_Shop_Id(shopA.getId()).size());
        ExtendedModelMap modelA = new ExtendedModelMap();
        assertEquals("shop-sales", merchantShopController.showShopSales(shopA.getId(), auth("m3-owner-a"), modelA));
        assertEquals(60.0, (Double) modelA.get("totalSales"), 0.001);
        assertEquals(3L, modelA.get("totalUnits"));
        ExtendedModelMap modelB = new ExtendedModelMap();
        merchantShopController.showShopSales(shopB.getId(), auth("m3-owner-b"), modelB);
        assertEquals(30.0, (Double) modelB.get("totalSales"), 0.001);
        assertEquals(1L, modelB.get("totalUnits"));
        assertThrows(AccessDeniedException.class,
                () -> merchantShopController.showShopSales(shopA.getId(), auth("m3-owner-b"), new ExtendedModelMap()));
    }

    @Test
    void emptyShopHasZeroSales() {
        Shop empty = createShop("m3-owner-empty", "Empty Shop");
        ExtendedModelMap model = new ExtendedModelMap();
        merchantShopController.showShopSales(empty.getId(), auth("m3-owner-empty"), model);
        assertTrue(((List<?>) model.get("sales")).isEmpty());
        assertEquals(0.0, (Double) model.get("totalSales"), 0.001);
        assertEquals(0L, model.get("totalUnits"));
    }

    private User createUser(String username, User.Role role) {
        return userRepository.save(new User(username, username, "unused-test-password", role));
    }

    private Shop createShop(String username, String name) {
        User owner = createUser(username, User.Role.MERCHANT);
        Merchant merchant = merchantRepository.save(new Merchant(name, owner));
        return shopRepository.save(new Shop(name, "Test shop", Set.of(), merchant));
    }

    private Product createProduct(Shop shop, String name, double price) {
        Product product = new Product();
        product.setName(name);
        product.setDescription("Test product");
        product.setPrice(price);
        product.setInventory(10);
        product.setShop(shop);
        return productRepository.saveAndFlush(product);
    }

    private Authentication auth(String username) {
        return new UsernamePasswordAuthenticationToken(username, "", List.of());
    }
}
