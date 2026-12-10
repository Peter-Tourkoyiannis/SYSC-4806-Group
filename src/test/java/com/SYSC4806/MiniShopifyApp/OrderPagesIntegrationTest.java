package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.*;
import com.SYSC4806.MiniShopifyApp.repository.*;
import com.SYSC4806.MiniShopifyApp.service.CheckoutService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderPagesIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private MerchantRepository merchantRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CheckoutService checkoutService;

    @Test
    void pagesRenderAndRejectUnauthorizedUsers() throws Exception {
        User buyer = userRepository.save(new User("Buyer", "page-buyer", "unused", User.Role.CUSTOMER));
        userRepository.save(new User("Other", "page-other", "unused", User.Role.CUSTOMER));
        User owner = userRepository.save(new User("Owner", "page-owner", "unused", User.Role.MERCHANT));
        User stranger = userRepository.save(new User("Other owner", "page-stranger", "unused", User.Role.MERCHANT));
        Merchant merchant = merchantRepository.save(new Merchant("Owner", owner));
        merchantRepository.save(new Merchant("Other owner", stranger));
        Shop shop = shopRepository.save(new Shop("Page Shop", "Description", Set.of(), merchant));
        Product product = new Product();
        product.setName("Page Product");
        product.setDescription("Description");
        product.setPrice(25.0);
        product.setInventory(5);
        product.setShop(shop);
        productRepository.saveAndFlush(product);
        Order order = checkoutService.checkoutCart(Map.of(product.getId(), 2), buyer);

        mockMvc.perform(get("/orders").with(user("page-buyer").roles("CUSTOMER")))
                .andExpect(status().isOk()).andExpect(view().name("my-orders"))
                .andExpect(model().attribute("orderHistory", hasSize(1)))
                .andExpect(content().string(containsString("My Orders")));
        mockMvc.perform(get("/orders").with(user("page-other").roles("CUSTOMER")))
                .andExpect(status().isOk()).andExpect(model().attribute("orderHistory", hasSize(0)));
        mockMvc.perform(get("/orders/{id}/detail", order.getId()).with(user("page-buyer").roles("CUSTOMER")))
                .andExpect(status().isOk()).andExpect(view().name("order-detail"))
                .andExpect(content().string(containsString("Page Product")));
        mockMvc.perform(get("/orders/{id}/detail", order.getId()).with(user("page-other").roles("CUSTOMER")))
                .andExpect(redirectedUrl("/access-denied"));
        mockMvc.perform(get("/merchant/shops/{id}/sales", shop.getId()).with(user("page-owner").roles("MERCHANT")))
                .andExpect(status().isOk()).andExpect(view().name("shop-sales"))
                .andExpect(model().attribute("totalSales", 50.0))
                .andExpect(content().string(containsString("Page Product")));
        mockMvc.perform(get("/merchant/shops/{id}/sales", shop.getId()).with(user("page-stranger").roles("MERCHANT")))
                .andExpect(redirectedUrl("/access-denied"));
        mockMvc.perform(get("/merchant/shops/{id}/sales", shop.getId()).with(user("page-buyer").roles("CUSTOMER")))
                .andExpect(redirectedUrl("/access-denied"));
    }
}
