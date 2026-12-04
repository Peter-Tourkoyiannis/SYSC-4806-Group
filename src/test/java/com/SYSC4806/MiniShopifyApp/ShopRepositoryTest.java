package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.Merchant;
import com.SYSC4806.MiniShopifyApp.model.Shop;
import com.SYSC4806.MiniShopifyApp.repository.MerchantRepository;
import com.SYSC4806.MiniShopifyApp.repository.ShopRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.persistence.EntityManager;

@SpringBootTest
@Transactional
class ShopRepositoryTest {

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void canSaveAndFindShop() {

        // Create and save a merchant
        Merchant merchant = new Merchant("Test Merchant");
        merchant = merchantRepository.save(merchant);

        // Create a shop belonging to that merchant
        Shop shop = new Shop(
                "Test Shop",
                "A shop for testing",
                Set.of("electronics", "computers"),
                merchant
        );

        // Save the shop
        Shop savedShop = shopRepository.save(shop);

        Long shopId = savedShop.getId();

        entityManager.flush();
        entityManager.clear();

        // Retrieve the shop
        Shop foundShop = shopRepository
                .findById(shopId)
                .orElseThrow();

        // Verify the results
        assertNotNull(shopId);
        assertEquals("Test Shop", foundShop.getName());
        assertEquals("A shop for testing",
                foundShop.getDescription());
        assertEquals(Set.of("electronics", "computers"),
                foundShop.getTags());
        assertEquals(merchant.getId(),
                foundShop.getMerchant().getId());
    }

    @Test
    void findByQPagesAndSorts() {
        for (int i = 1; i <= 12; i++)
            shopRepository.save(new Shop(String.format("Pg Shop %02d", i), "d", new HashSet<>(), null));

        Page<Shop> first = shopRepository.findByQ("pg shop", PageRequest.of(0, 9, Sort.by("name")));
        Page<Shop> second = shopRepository.findByQ("pg shop", PageRequest.of(1, 9, Sort.by("name")));
        Page<Shop> desc = shopRepository.findByQ("pg shop", PageRequest.of(0, 9, Sort.by("name").descending()));

        assertEquals(12, first.getTotalElements());
        assertEquals(9, first.getContent().size());
        assertEquals(3, second.getContent().size());
        assertEquals("Pg Shop 12", desc.getContent().get(0).getName());
    }

    @Test
    void findByQCountsShopWithTwoMatchingTagsOnce() {
        shopRepository.save(new Shop("Dup", "d", new HashSet<>(Set.of("tech", "techno")), null));

        Page<Shop> result = shopRepository.findByQ("tech", PageRequest.of(0, 9));

        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().size());
    }
}
