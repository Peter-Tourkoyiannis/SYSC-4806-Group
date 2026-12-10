package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.Merchant;
import com.SYSC4806.MiniShopifyApp.model.Order;
import com.SYSC4806.MiniShopifyApp.model.OrderItem;
import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.model.Shop;
import com.SYSC4806.MiniShopifyApp.model.User;
import com.SYSC4806.MiniShopifyApp.repository.MerchantRepository;
import com.SYSC4806.MiniShopifyApp.repository.OrderItemRepository;
import com.SYSC4806.MiniShopifyApp.repository.OrderRepository;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.repository.ShopRepository;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.ModelAndView;

import java.util.Set;
import java.util.List;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import org.springframework.data.domain.Page;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MerchantShopFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EntityManager entityManager;

    @Test
    void loginAndRegisterFormsArePublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeExists("registerForm"));
    }

    @Test
    void registrationCreatesHashedMerchantAccountAndRedirectsToLogin() throws Exception {
        MvcResult result = mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Garden Goods")
                        .param("username", "GardenOwner")
                        .param("password", "password123")
                        .param("role", "MERCHANT"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertEquals("/login?registered", result.getResponse().getRedirectedUrl());
        User user = userRepository.findByUsernameIgnoreCase("gardenowner").orElseThrow();
        assertTrue(passwordEncoder.matches("password123", user.getPassword()));
        assertTrue(!"password123".equals(user.getPassword()));
        assertEquals(User.Role.MERCHANT, user.getRole());
        assertEquals("Garden Goods",
                merchantRepository.findByUser_UsernameIgnoreCase("gardenowner").orElseThrow().getName());

        MvcResult login = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "gardenowner")
                        .param("password", "password123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mockMvc.perform(get("/merchant/home").session(session))
                .andExpect(status().isOk())
                .andExpect(model().attribute("currentUsername", "gardenowner"))
                .andExpect(content().string(containsString("gardenowner")));
    }

    @Test
    void registrationRejectsBlankNameWithoutSaving() throws Exception {
        long userCount = userRepository.count();
        long merchantCount = merchantRepository.count();

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", " ")
                        .param("username", "gardenowner")
                        .param("password", "password123")
                        .param("role", "MERCHANT"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerForm", "name"));

        assertEquals(userCount, userRepository.count());
        assertEquals(merchantCount, merchantRepository.count());
    }

    @Test
    void applicationPagesRequireLoginButLoginAndRegistrationRemainPublic() throws Exception {
        mockMvc.perform(get("/merchant/home"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/shops"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));

        mockMvc.perform(get("/shops").with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(view().name("shops"));
    }

    @Test
    void createShopUsesAuthenticatedMerchantAndListsOnlyTheirShops() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        createMerchant("other", "Other");

        mockMvc.perform(get("/merchant/shops/new").with(user("owner").roles("MERCHANT")))
                .andExpect(status().isOk())
                .andExpect(view().name("create-shop"))
                .andExpect(content().string(containsString("Owner")));

        MvcResult result = mockMvc.perform(post("/merchant/shops")
                        .with(user("owner").roles("MERCHANT"))
                        .with(csrf())
                        .param("shopName", "Owner Shop")
                        .param("description", "A test shop")
                        .param("tagsString", "garden, gifts"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String redirectUrl = result.getResponse().getRedirectedUrl();
        assertTrue(redirectUrl != null && redirectUrl.matches("/merchant/shops/\\d+/dashboard"));
        Shop shop = shopRepository.findByMerchant_Id(owner.getId()).get(0);
        assertEquals("Owner Shop", shop.getName());
        assertEquals(Set.of("garden", "gifts"), shop.getTags());

        mockMvc.perform(get("/merchant/home").with(user("owner").roles("MERCHANT")))
                .andExpect(status().isOk())
                .andExpect(view().name("merchant-home"))
                .andExpect(model().attribute("shops", hasSize(1)))
                .andExpect(content().string(containsString("Owner Shop")))
                .andExpect(content().string(not(containsString("Other Shop"))));
    }

    @Test
    void blankShopNameShowsValidationErrorAndDoesNotSave() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");

        mockMvc.perform(post("/merchant/shops")
                        .with(user("owner").roles("MERCHANT"))
                        .with(csrf())
                        .param("shopName", " ")
                        .param("description", "A test shop"))
                .andExpect(status().isOk())
                .andExpect(view().name("create-shop"))
                .andExpect(model().attributeHasFieldErrors("shopForm", "shopName"));

        assertTrue(shopRepository.findByMerchant_Id(owner.getId()).isEmpty());
    }

    @Test
    void duplicateShopNameIsRejectedAcrossMerchantsIgnoringCase() throws Exception {
        Merchant firstOwner = createMerchant("first-owner", "First Owner");
        shopRepository.save(new Shop("Garden Shop", "Existing shop", Set.of(), firstOwner));
        Merchant secondOwner = createMerchant("second-owner", "Second Owner");

        mockMvc.perform(post("/merchant/shops")
                        .with(user("second-owner").roles("MERCHANT"))
                        .with(csrf())
                        .param("shopName", " garden shop ")
                        .param("description", "Another shop"))
                .andExpect(status().isOk())
                .andExpect(view().name("create-shop"))
                .andExpect(model().attributeHasFieldErrors("shopForm", "shopName"));

        assertTrue(shopRepository.findByMerchant_Id(secondOwner.getId()).isEmpty());
    }

    @Test
    void onlyShopOwnerCanViewAndEditShop() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        createMerchant("other", "Other");
        Shop shop = shopRepository.save(
                new Shop("Existing Shop", "Existing description", Set.of("home"), owner));

        mockMvc.perform(get("/merchant/shops/{id}/edit", shop.getId())
                        .with(user("owner").roles("MERCHANT")))
                .andExpect(status().isOk())
                .andExpect(view().name("edit-shop"))
                .andExpect(model().attribute("shopId", shop.getId()));

        MvcResult deniedResult = mockMvc.perform(get("/merchant/shops/{id}/dashboard", shop.getId())
                        .with(user("other").roles("MERCHANT")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();

        MockHttpSession deniedSession = (MockHttpSession) deniedResult.getRequest().getSession(false);
        mockMvc.perform(get("/access-denied")
                        .session(deniedSession)
                        .with(user("other").roles("MERCHANT")))
                .andExpect(status().isOk())
                .andExpect(view().name("access-denied"))
                .andExpect(model().attribute("currentRole", "MERCHANT"))
                .andExpect(model().attribute("requiredRole", "SHOP OWNER"))
                .andExpect(content().string(containsString("Retry!")))
                .andExpect(content().string(containsString("Close")));

        mockMvc.perform(post("/merchant/shops/{id}/edit", shop.getId())
                        .with(user("other").roles("MERCHANT"))
                        .with(csrf())
                        .param("name", "Stolen Shop")
                        .param("description", "Changed")
                        .param("tagsString", "bad"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"));

        entityManager.flush();
        entityManager.clear();
        Shop unchanged = shopRepository.findById(shop.getId()).orElseThrow();
        assertEquals("Existing Shop", unchanged.getName());
        assertEquals("Existing description", unchanged.getDescription());
    }

    @Test
    void shopOwnerCanDeleteShopAndItsProducts() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(
                new Shop("Shop to delete", "Description", Set.of("home"), owner));
        Product product = new Product();
        product.setName("Product to delete");
        product.setDescription("Description");
        product.setPrice(10);
        product.setInventory(3);
        product.setShop(shop);
        product = productRepository.saveAndFlush(product);

        mockMvc.perform(post("/merchant/shops/{id}/delete", shop.getId())
                        .with(user("owner").roles("MERCHANT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/merchant/home"));

        entityManager.flush();
        entityManager.clear();
        assertTrue(shopRepository.findById(shop.getId()).isEmpty());
        assertTrue(productRepository.findById(product.getId()).isEmpty());
    }

    @Test
    void anotherMerchantCannotDeleteShop() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        createMerchant("other", "Other");
        Shop shop = shopRepository.save(
                new Shop("Protected shop", "Description", Set.of(), owner));

        mockMvc.perform(post("/merchant/shops/{id}/delete", shop.getId())
                        .with(user("other").roles("MERCHANT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"));

        assertTrue(shopRepository.findById(shop.getId()).isPresent());
    }

    @Test
    void shopWithProductsInOrderHistoryCannotBeDeleted() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(
                new Shop("Shop with orders", "Description", Set.of(), owner));
        Product product = new Product();
        product.setName("Ordered product");
        product.setDescription("Description");
        product.setPrice(10);
        product.setInventory(3);
        product.setShop(shop);
        product = productRepository.saveAndFlush(product);

        Order order = orderRepository.saveAndFlush(new Order());
        orderItemRepository.saveAndFlush(new OrderItem(1, 10, product, order));

        MvcResult result = mockMvc.perform(post("/merchant/shops/{id}/delete", shop.getId())
                        .with(user("owner").roles("MERCHANT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/merchant/shops/" + shop.getId() + "/dashboard"))
                .andReturn();

        assertTrue(shopRepository.findById(shop.getId()).isPresent());
        assertTrue(productRepository.findById(product.getId()).isPresent());
        assertEquals("This shop can't be deleted because it has products in customer order history.",
                result.getFlashMap().get("shopError"));
    }

    @Test
    void blankShopNameRejectsEditWithoutChangingShop() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(
                new Shop("Existing Shop", "Existing description", Set.of("home"), owner));

        mockMvc.perform(post("/merchant/shops/{id}/edit", shop.getId())
                        .with(user("owner").roles("MERCHANT"))
                        .with(csrf())
                        .param("name", " ")
                        .param("description", "Changed")
                        .param("tagsString", "garden"))
                .andExpect(status().isOk())
                .andExpect(view().name("edit-shop"))
                .andExpect(model().attributeHasFieldErrors("editShopForm", "name"));

        assertEquals("Existing Shop", shopRepository.findById(shop.getId()).orElseThrow().getName());
    }

    @Test
    void duplicateShopNameIsRejectedWhenEditingIgnoringCase() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        Shop existing = shopRepository.save(
                new Shop("Existing Shop", "First description", Set.of(), owner));
        Shop edited = shopRepository.save(
                new Shop("Another Shop", "Second description", Set.of(), owner));

        mockMvc.perform(post("/merchant/shops/{id}/edit", edited.getId())
                        .with(user("owner").roles("MERCHANT"))
                        .with(csrf())
                        .param("name", " existing shop ")
                        .param("description", "Changed description")
                        .param("tagsString", "garden"))
                .andExpect(status().isOk())
                .andExpect(view().name("edit-shop"))
                .andExpect(model().attributeHasFieldErrors("editShopForm", "name"));

        assertEquals("Another Shop", shopRepository.findById(edited.getId()).orElseThrow().getName());
        assertEquals("Existing Shop", shopRepository.findById(existing.getId()).orElseThrow().getName());
    }

    @Test
    void customerCannotAccessMerchantManagementButProductImagesArePublic() throws Exception {
        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Public Shop", "Description", Set.of(), owner));
        Product product = new Product();
        product.setName("Visible Product");
        product.setDescription("Image test");
        product.setShop(shop);
        product.setImageBytes(new byte[]{1, 2, 3});
        product.setImageContentType("image/png");
        product = productRepository.save(product);

        MvcResult deniedResult = mockMvc.perform(get("/merchant/home")
                        .with(user("customer").roles("CUSTOMER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/access-denied"))
                .andReturn();
        MockHttpSession deniedSession = (MockHttpSession) deniedResult.getRequest().getSession(false);
        mockMvc.perform(get("/access-denied")
                        .session(deniedSession)
                        .with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("currentRole", "CUSTOMER"))
                .andExpect(model().attribute("requiredRole", "MERCHANT"))
                .andExpect(content().string(containsString("not permitted to access this")));

        mockMvc.perform(get("/merchant/products/{id}/image", product.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/merchant/products/{id}/image", product.getId())
                        .with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
    }

    @Test
    void testRestockProduct() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("quantity", "5").param("version", product.getVersion().toString())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/merchant/shops/" + shop.getId() + "/dashboard"));

        entityManager.flush();
        entityManager.clear();

        Product updatedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(15, updatedProduct.getInventory());
        assertEquals(5, updatedProduct.getThreshold());

    }

    @Test
    void testRestockSoldOutProduct() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 0, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("quantity", "10").param("version", product.getVersion().toString())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/merchant/shops/" + shop.getId() + "/dashboard"));

        entityManager.flush();
        entityManager.clear();

        Product updatedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(10, updatedProduct.getInventory());
        assertEquals(5, updatedProduct.getThreshold());

        assertTrue(productRepository.findLowStockProductsByShopId(shop.getId()).isEmpty());

    }

    @Test
    void testRestockZeroQuantity() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("quantity", "0").param("version", product.getVersion().toString())).andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(10, unchangedProduct.getInventory());

    }

    @Test
    void testRestockNegativeQuantity() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("quantity", "-5").param("version", product.getVersion().toString())).andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(10, unchangedProduct.getInventory());

    }

    @Test
    void testRestockInventoryOverflow() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", Integer.MAX_VALUE - 5, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("quantity", "10").param("version", product.getVersion().toString())).andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(Integer.MAX_VALUE - 5, unchangedProduct.getInventory());

    }

    @Test
    void testUpdateThreshold() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/threshold", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("threshold", "15").param("version", product.getVersion().toString())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/merchant/shops/" + shop.getId() + "/dashboard"));

        entityManager.flush();
        entityManager.clear();

        Product updatedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(15, updatedProduct.getThreshold());
        assertEquals(10, updatedProduct.getInventory());
        assertEquals(1, productRepository.findLowStockProductsByShopId(shop.getId()).size());

    }

    @Test
    void testNegativeThreshold() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/threshold", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("threshold", "-5").param("version", product.getVersion().toString())).andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(5, unchangedProduct.getThreshold());
        assertEquals(10, unchangedProduct.getInventory());

    }

    @Test
    void testZeroThreshold() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/threshold", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("threshold", "0").param("version", product.getVersion().toString())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/merchant/shops/" + shop.getId() + "/dashboard"));

        entityManager.flush();
        entityManager.clear();

        Product updatedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(0, updatedProduct.getThreshold());
        assertEquals(10, updatedProduct.getInventory());

    }

    @Test
    void testUnauthorizedRestock() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        createMerchant("other", "Other");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("other").roles("MERCHANT")).with(csrf()).param("quantity", "5").param("version", product.getVersion().toString())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/access-denied"));

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(10, unchangedProduct.getInventory());
        assertEquals(5, unchangedProduct.getThreshold());

    }

    @Test
    void testUnauthorizedThresholdUpdate() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        createMerchant("other", "Other");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);

        mockMvc.perform(post("/merchant/products/{id}/threshold", product.getId()).with(user("other").roles("MERCHANT")).with(csrf()).param("threshold", "15").param("version", product.getVersion().toString())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/access-denied"));

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(5, unchangedProduct.getThreshold());
        assertEquals(10, unchangedProduct.getInventory());

    }

    @Test
    void testRestockVersionConflict() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);
        Long outdatedVersion = product.getVersion();

        product.setInventory(20);
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/merchant/products/{id}/restock", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("quantity", "5").param("version", outdatedVersion.toString())).andExpect(status().isConflict());

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(20, unchangedProduct.getInventory());
        assertEquals(5, unchangedProduct.getThreshold());

    }

    @Test
    void testThresholdVersionConflict() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Product product = createProduct("Laptop", 10, 5, shop);
        Long outdatedVersion = product.getVersion();

        product.setThreshold(10);
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/merchant/products/{id}/threshold", product.getId()).with(user("owner").roles("MERCHANT")).with(csrf()).param("threshold", "15").param("version", outdatedVersion.toString())).andExpect(status().isConflict());

        entityManager.flush();
        entityManager.clear();

        Product unchangedProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(10, unchangedProduct.getThreshold());
        assertEquals(10, unchangedProduct.getInventory());

    }

    @Test
    void testDashboardLowStockProducts() throws Exception {

        Merchant owner = createMerchant("owner", "Owner");
        Merchant other = createMerchant("other", "Other");
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), owner));
        Shop otherShop = shopRepository.save(new Shop("Other Shop", "Description", Set.of(), other));

        Product lowStock = createProduct("Laptop", 3, 5, shop);
        Product equalStock = createProduct("Keyboard", 5, 5, shop);
        Product highStock = createProduct("Monitor", 10, 5, shop);
        Product soldOut = createProduct("Mouse", 0, 5, shop);
        Product otherProduct = createProduct("Tablet", 2, 5, otherShop);

        entityManager.flush();
        entityManager.clear();

        MvcResult result = mockMvc.perform(get("/merchant/shops/{id}/dashboard", shop.getId()).with(user("owner").roles("MERCHANT"))).andExpect(status().isOk()).andExpect(view().name("shop-dashboard")).andExpect(model().attribute("underStockThresholdProducts", hasSize(3))).andReturn();

        List<?> products = (List<?>) result.getModelAndView().getModel().get("underStockThresholdProducts");
        Set<Long> productIds = products.stream().map(product -> ((Product) product).getId()).collect(Collectors.toSet());

        assertTrue(productIds.contains(lowStock.getId()));
        assertTrue(productIds.contains(equalStock.getId()));
        assertTrue(productIds.contains(soldOut.getId()));
        assertTrue(!productIds.contains(highStock.getId()));
        assertTrue(!productIds.contains(otherProduct.getId()));

    }

    @Test
    void testStorefrontExcludesSoldOutProducts() throws Exception {

        Merchant merchant = createMerchant("merchant1", "Test Merchant");

        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        Product inStock = createProduct("Laptop", 10, 5, shop);
        Product lowStock = createProduct("Keyboard", 1, 5, shop);
        Product soldOut = createProduct("Monitor", 0, 5, shop);

        entityManager.flush();
        entityManager.clear();

        ModelAndView result = mockMvc.perform(get("/shops/{id}", shop.getId()).with(user("customer").roles("CUSTOMER"))).andExpect(status().isOk()).andExpect(view().name("storefront")).andExpect(model().attributeExists("products")).andReturn().getModelAndView();

        assertNotNull(result);

        Page<?> products = (Page<?>) result.getModel().get("products");
        Set<Long> productIds = products.getContent().stream().map(product -> ((Product) product).getId()).collect(java.util.stream.Collectors.toSet());

        assertEquals(2, products.getTotalElements());
        assertTrue(productIds.contains(inStock.getId()));
        assertTrue(productIds.contains(lowStock.getId()));
        assertFalse(productIds.contains(soldOut.getId()));

    }

    // Helpers

    private Merchant createMerchant(String username, String name) {
        User user = userRepository.save(new User(
                name, username, passwordEncoder.encode("password123"), User.Role.MERCHANT));
        return merchantRepository.save(new Merchant(name, user));
    }

    private Product createProduct(String name, int inventory, int threshold, Shop shop) {

        Product product = new Product();
        product.setName(name);
        product.setDescription("Test product");
        product.setPrice(10.00);
        product.setInventory(inventory);
        product.setThreshold(threshold);
        product.setShop(shop);

        return productRepository.saveAndFlush(product);

    }
}
