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
import org.springframework.data.domain.Sort;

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

    @Test
    void testExcludeSoldOutProducts() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        Product inStock = createProduct("In Stock", 10, 5, shop);
        Product lowStock = createProduct("Low Stock", 1, 5, shop);
        Product soldOut = createProduct("Sold Out", 0, 5, shop);

        entityManager.flush();
        entityManager.clear();

        Page<Product> products = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "", 0, PageRequest.of(0, 9));
        Set<Long> productIds = products.getContent().stream().map(Product::getId).collect(Collectors.toSet());

        assertEquals(2, products.getTotalElements());
        assertTrue(productIds.contains(inStock.getId()));
        assertTrue(productIds.contains(lowStock.getId()));
        assertFalse(productIds.contains(soldOut.getId()));

    }

    @Test
    void testRestockedProductReappears() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));
        Product product = createProduct("Laptop", 0, 5, shop);

        entityManager.flush();
        entityManager.clear();

        Page<Product> before = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "", 0, PageRequest.of(0, 9));

        assertTrue(before.isEmpty());

        Product restockedProduct = productRepository.findById(product.getId()).orElseThrow();
        restockedProduct.setInventory(10);
        productRepository.save(restockedProduct);

        entityManager.flush();
        entityManager.clear();

        Page<Product> after = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "", 0, PageRequest.of(0, 9));

        assertEquals(1, after.getTotalElements());
        assertEquals(product.getId(), after.getContent().get(0).getId());

    }

    @Test
    void testSearchExcludesSoldOutProducts() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        Product laptop = createProduct("Laptop", 10, 5, shop);
        createProduct("Laptop Bag", 0, 5, shop);
        createProduct("Monitor", 15, 5, shop);

        entityManager.flush();
        entityManager.clear();

        Page<Product> products = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "lap", 0, PageRequest.of(0, 9));

        assertEquals(1, products.getTotalElements());
        assertEquals(laptop.getId(), products.getContent().get(0).getId());

    }

    @Test
    void testInStockProductsByShop() {

        Merchant firstMerchant = merchantRepository.save(new Merchant("First Merchant"));
        Merchant secondMerchant = merchantRepository.save(new Merchant("Second Merchant"));

        Shop firstShop = shopRepository.save(new Shop("First Shop", "Description", Set.of(), firstMerchant));
        Shop secondShop = shopRepository.save(new Shop("Second Shop", "Description", Set.of(), secondMerchant));

        Product firstProduct = createProduct("First Product", 10, 5, firstShop);
        Product secondProduct = createProduct("Second Product", 10, 5, secondShop);
        createProduct("Sold Out", 0, 5, firstShop);

        entityManager.flush();
        entityManager.clear();

        Page<Product> products = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(firstShop.getId(), "", 0, PageRequest.of(0, 9));

        assertEquals(1, products.getTotalElements());
        assertEquals(firstProduct.getId(), products.getContent().get(0).getId());
        assertNotEquals(secondProduct.getId(), products.getContent().get(0).getId());

    }

    @Test
    void testInStockProductSorting() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        createProduct("Monitor", 10, 5, shop);
        createProduct("Keyboard", 5, 5, shop);
        createProduct("Mouse", 15, 5, shop);
        createProduct("Adapter", 0, 5, shop);

        entityManager.flush();
        entityManager.clear();

        Page<Product> products = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "", 0, PageRequest.of(0, 9, Sort.by("name").ascending()));

        assertEquals(3, products.getTotalElements());
        assertEquals("Keyboard", products.getContent().get(0).getName());
        assertEquals("Monitor", products.getContent().get(1).getName());
        assertEquals("Mouse", products.getContent().get(2).getName());

    }

    @Test
    void testInStockProductPagination() {

        Merchant merchant = merchantRepository.save(new Merchant("Test Merchant"));
        Shop shop = shopRepository.save(new Shop("Test Shop", "Description", Set.of(), merchant));

        createProduct("Product A", 10, 5, shop);
        createProduct("Product B", 5, 5, shop);
        createProduct("Product C", 15, 5, shop);
        createProduct("Product D", 0, 5, shop);
        createProduct("Product E", 0, 5, shop);

        entityManager.flush();
        entityManager.clear();

        Page<Product> firstPage = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "", 0, PageRequest.of(0, 2, Sort.by("name").ascending()));
        Page<Product> secondPage = productRepository.findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(shop.getId(), "", 0, PageRequest.of(1, 2, Sort.by("name").ascending()));

        assertEquals(3, firstPage.getTotalElements());
        assertEquals(2, firstPage.getTotalPages());
        assertEquals(2, firstPage.getNumberOfElements());
        assertEquals(1, secondPage.getNumberOfElements());
        assertEquals("Product A", firstPage.getContent().get(0).getName());
        assertEquals("Product B", firstPage.getContent().get(1).getName());
        assertEquals("Product C", secondPage.getContent().get(0).getName());
        assertFalse(firstPage.isLast());
        assertTrue(secondPage.isLast());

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
