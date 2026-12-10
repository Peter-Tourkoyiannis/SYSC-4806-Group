package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.model.User;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;
import com.SYSC4806.MiniShopifyApp.repository.SavedCartRepository;
import com.SYSC4806.MiniShopifyApp.service.CartService;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class CartIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SavedCartRepository savedCartRepository;

    @Autowired
    private CartService cartService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private Product product;
    private User firstUser;
    private User secondUser;

    private String firstUsername;
    private String secondUsername;

    private static final String PASSWORD = "password123";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .addFilters(context.getBean(
                        "springSecurityFilterChain", Filter.class))
                .build();

        firstUsername = "john-" + UUID.randomUUID();
        secondUsername = "sarah-" + UUID.randomUUID();

        firstUser = userRepository.save(
                new User("John", firstUsername,
                        passwordEncoder.encode(PASSWORD),
                        User.Role.CUSTOMER));

        secondUser = userRepository.save(
                new User("Sarah", secondUsername,
                        passwordEncoder.encode(PASSWORD),
                        User.Role.CUSTOMER));

        product = new Product();
        product.setName("Laptop");
        product.setPrice(900);
        product.setInventory(5);

        product = productRepository.saveAndFlush(product);
    }

    @AfterEach
    void cleanUp() {

        if (TestTransaction.isActive()) {
            return;
        }

        deleteUserAndCart(firstUser);
        deleteUserAndCart(secondUser);

        if (product != null && product.getId() != null) {
            productRepository.deleteById(product.getId());
        }
    }

    private void deleteUserAndCart(User user) {

        if (user != null) {
            savedCartRepository.findByUser(user)
                    .ifPresent(savedCartRepository::delete);

            userRepository.delete(user);
        }
    }

    private MockHttpServletRequestBuilder csrfPost(
            String path,
            MockHttpSession session,
            String tokenPage) throws Exception {

        MvcResult result = mockMvc.perform(
                        get(tokenPage).session(session))
                .andExpect(status().isOk())
                .andReturn();

        CsrfToken token = (CsrfToken) result.getRequest()
                .getAttribute(CsrfToken.class.getName());

        assertNotNull(token);

        return post(path)
                .session(session)
                .param(token.getParameterName(), token.getToken());
    }

    private MockHttpSession login(String username) throws Exception {

        MockHttpSession session =
                new MockHttpSession(context.getServletContext());

        MvcResult result = mockMvc.perform(
                        csrfPost("/login", session, "/login")
                                .param("username", username)
                                .param("password", PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession authenticatedSession =
                (MockHttpSession) result.getRequest()
                        .getSession(false);

        assertNotNull(authenticatedSession);

        mockMvc.perform(get("/cart")
                        .session(authenticatedSession))
                .andExpect(status().isOk());

        return authenticatedSession;
    }

    private void addProduct(
            MockHttpSession session,
            int quantity) throws Exception {

        mockMvc.perform(csrfPost("/cart/add", session, "/cart")
                        .param("productId",
                                product.getId().toString())
                        .param("quantity",
                                String.valueOf(quantity)))
                .andExpect(redirectedUrl("/cart"));
    }

    @Test
    void testUserCartIsolation() throws Exception {

        MockHttpSession session1 = login(firstUsername);
        MockHttpSession session2 = login(secondUsername);

        addProduct(session1, 2);
        addProduct(session2, 3);

        mockMvc.perform(get("/cart").session(session1))
                .andExpect(status().isOk())
                .andExpect(view().name("cart"))
                .andExpect(model().attribute("quantities",
                        Map.of(product.getId(), 2)))
                .andExpect(model().attribute("total", 1800.0));

        mockMvc.perform(get("/cart").session(session2))
                .andExpect(status().isOk())
                .andExpect(view().name("cart"))
                .andExpect(model().attribute("quantities",
                        Map.of(product.getId(), 3)))
                .andExpect(model().attribute("total", 2700.0));
    }

    @Test
    void testCartSurvivesLogoutAndLogin() throws Exception {

        MockHttpSession firstSession = login(firstUsername);

        addProduct(firstSession, 2);

        mockMvc.perform(
                        csrfPost("/logout", firstSession, "/cart"))
                .andExpect(redirectedUrl("/login?logout"));

        assertTrue(firstSession.isInvalid());

        MockHttpSession newSession = login(firstUsername);

        mockMvc.perform(get("/cart").session(newSession))
                .andExpect(status().isOk())
                .andExpect(view().name("cart"))
                .andExpect(model().attribute("quantities",
                        Map.of(product.getId(), 2)))
                .andExpect(model().attribute("total", 1800.0));

        assertEquals(2,
                cartService.getItemCount(firstUsername));
    }

    @Test
    @Transactional
    void testSuccessfulCheckoutClearsCart() throws Exception {

        MockHttpSession session = login(firstUsername);

        addProduct(session, 2);

        mockMvc.perform(
                        csrfPost("/checkout", session, "/cart"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/orders/*"));

        assertTrue(
                cartService.getItems(firstUsername).isEmpty());

        Product updatedProduct = productRepository
                .findById(product.getId())
                .orElseThrow();

        assertEquals(3, updatedProduct.getInventory());
    }

    @Test
    void testFailedCheckoutPreservesCart() throws Exception {

        MockHttpSession session = login(firstUsername);

        addProduct(session, 2);

        // Stock decreases after the customer adds the product.
        product.setInventory(1);
        product = productRepository.saveAndFlush(product);

        mockMvc.perform(
                        csrfPost("/checkout", session, "/cart"))
                .andExpect(status().isOk())
                .andExpect(view().name("checkout"))
                .andExpect(model().attributeExists("error"));

        assertEquals(
                Map.of(product.getId(), 2),
                cartService.getItems(firstUsername));
    }

    @Test
    void testStockWarnings() throws Exception {

        MockHttpSession session = login(firstUsername);

        addProduct(session, 4);

        // Inventory decreases from 5 to 2.
        product.setInventory(2);
        product = productRepository.saveAndFlush(product);

        mockMvc.perform(get("/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString(
                                "left in stock. Please reduce your quantity.")))
                .andExpect(model().attribute("quantities",
                        Map.of(product.getId(), 4)));

        // Product becomes completely out of stock.
        product.setInventory(0);
        product = productRepository.saveAndFlush(product);

        mockMvc.perform(get("/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString(
                                "Out of stock. Please remove this product.")))
                .andExpect(model().attribute("quantities",
                        Map.of(product.getId(), 4)));
    }
}