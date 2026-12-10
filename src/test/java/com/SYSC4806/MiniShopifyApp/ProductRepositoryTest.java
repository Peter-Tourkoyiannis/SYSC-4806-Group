package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.Merchant;
import com.SYSC4806.MiniShopifyApp.model.Shop;
import com.SYSC4806.MiniShopifyApp.model.Product;

import com.SYSC4806.MiniShopifyApp.repository.MerchantRepository;
import com.SYSC4806.MiniShopifyApp.repository.ShopRepository;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ProductRepositoryTest {

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void canSaveAndFindProduct() {

        // Create and save a merchant
        Merchant merchant = new Merchant("Test Merchant");
        merchant = merchantRepository.save(merchant);

        // Create and save a shop
        Shop shop = new Shop(
                "Test Shop",
                "A shop for testing",
                Set.of("electronics"),
                merchant
        );

        shop = shopRepository.save(shop);
        Long shopId = shop.getId();

        // Create a product
        Product product = new Product();
        product.setName("Laptop");
        product.setDescription("A laptop for testing");
        product.setPrice(999.99);
        product.setInventory(10);
        product.setShop(shop);

        // Save the product
        Product savedProduct = productRepository.save(product);

        Long productId = savedProduct.getId();

        entityManager.flush();
        entityManager.clear();

        // Retrieve the product
        Product foundProduct = productRepository
                .findById(productId)
                .orElseThrow();

        // Verify the results
        assertNotNull(productId);
        assertEquals("Laptop", foundProduct.getName());
        assertEquals("A laptop for testing",
                foundProduct.getDescription());
        assertEquals(999.99, foundProduct.getPrice(), 0.001);
        assertEquals(10, foundProduct.getInventory());
        assertEquals(shopId, foundProduct.getShop().getId());
    }

    @Test
    void testLowStockProducts() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        Product below = createProduct("Below Threshold", 3, 5, shop);
        Product equal = createProduct("Equal Threshold", 5, 5, shop);
        Product above = createProduct("Above Threshold", 10, 5, shop);
        Product soldOut = createProduct("Sold Out", 0, 5, shop);

        entityManager.flush();
        entityManager.clear();

        List<Product> products = productRepository.findLowStockProductsByShopId(shop.getId());
        Set<Long> productIds = products.stream().map(Product::getId).collect(Collectors.toSet());

        assertEquals(3, products.size());
        assertTrue(productIds.contains(below.getId()));
        assertTrue(productIds.contains(equal.getId()));
        assertFalse(productIds.contains(above.getId()));
        assertTrue(productIds.contains(soldOut.getId()));

    }

    @Test
    void testLowStockProductsByShop() {

        Merchant firstMerchant = merchantRepository.save(new Merchant("First Merchant"));
        Merchant secondMerchant = merchantRepository.save(new Merchant("Second Merchant"));

        Shop firstShop = shopRepository.save(new Shop("First Shop", "Description", Set.of(), firstMerchant));
        Shop secondShop = shopRepository.save(new Shop("Second Shop", "Description", Set.of(), secondMerchant));

        Product firstProduct = createProduct("First Product", 2, 5, firstShop);
        Product secondProduct = createProduct("Second Product", 3, 5, secondShop);

        entityManager.flush();
        entityManager.clear();

        List<Product> products = productRepository.findLowStockProductsByShopId(firstShop.getId());

        assertEquals(1, products.size());
        assertEquals(firstProduct.getId(), products.get(0).getId());
        assertNotEquals(secondProduct.getId(), products.get(0).getId());

    }

    @Test
    void testIndividualProductThresholds() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        Product firstProduct = createProduct("First Product", 7, 5, shop);
        Product secondProduct = createProduct("Second Product", 7, 10, shop);

        entityManager.flush();
        entityManager.clear();

        List<Product> products = productRepository.findLowStockProductsByShopId(shop.getId());

        assertEquals(1, products.size());
        assertEquals(secondProduct.getId(), products.get(0).getId());
        assertNotEquals(firstProduct.getId(), products.get(0).getId());

    }

    @Test
    void testNoLowStockProducts() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        createProduct("First Product", 10, 5, shop);
        createProduct("Second Product", 20, 5, shop);

        entityManager.flush();
        entityManager.clear();

        List<Product> products = productRepository.findLowStockProductsByShopId(shop.getId());

        assertTrue(products.isEmpty());

    }

    @Test
    void testThresholdPersistence() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        Product product = createProduct("Laptop", 10, 15, shop);

        entityManager.flush();
        entityManager.clear();

        Product foundProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(15, foundProduct.getThreshold());

    }

    // Helper(s)

    private Product createProduct(String name, int inventory, int threshold, Shop shop) {

        Product product = new Product();
        product.setName(name);
        product.setDescription("Test product");
        product.setPrice(10.00);
        product.setInventory(inventory);
        product.setThreshold(threshold);
        product.setShop(shop);

        return productRepository.save(product);
    }

    @Test
    void searchInShopReturnsOnlyThatShopsProducts() {
        Shop a = shopRepository.save(new Shop("A", "d", new HashSet<>(), null));
        Shop b = shopRepository.save(new Shop("B", "d", new HashSet<>(), null));
        productRepository.save(product(a, "Laptop"));
        productRepository.save(product(b, "Laptop Bag"));

        Page<Product> result = productRepository.findByShop_IdAndNameContainingIgnoreCase(
                a.getId(), "lap", PageRequest.of(0, 9));

        assertEquals(1, result.getTotalElements());
        assertEquals("Laptop", result.getContent().get(0).getName());
    }

    //helper method for testing
    private Product product(Shop shop, String name) {
        Product p = new Product();
        p.setName(name);
        p.setDescription("test");
        p.setPrice(10.0);
        p.setInventory(5);
        p.setShop(shop);
        return p;

    }
}
