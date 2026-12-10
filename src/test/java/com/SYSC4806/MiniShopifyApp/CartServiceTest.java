package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.User;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;
import com.SYSC4806.MiniShopifyApp.repository.SavedCartRepository;
import com.SYSC4806.MiniShopifyApp.service.CartService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class CartServiceTest {

    @Autowired
    private CartService cartService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SavedCartRepository savedCartRepository;

    private User user;
    private User secondUser;
    private String username;
    private String secondUsername;

    @BeforeEach
    void setUp() {

        username = "john-" + UUID.randomUUID();
        secondUsername = "sarah-" + UUID.randomUUID();

        user = userRepository.save(
                new User("John", username,
                        "password", User.Role.CUSTOMER));

        secondUser = userRepository.save(
                new User("Sarah", secondUsername,
                        "password", User.Role.CUSTOMER));
    }

    @AfterEach
    void cleanUp() {
        deleteUserAndCart(user);
        deleteUserAndCart(secondUser);
    }

    private void deleteUserAndCart(User user) {
        if (user != null) {
            savedCartRepository.findByUser(user)
                    .ifPresent(savedCartRepository::delete);

            userRepository.delete(user);
        }
    }

    @Test
    void testAddProduct() {

        cartService.add(username, 1L, 2);

        assertEquals(2,
                cartService.getItems(username).get(1L));
    }

    @Test
    void testMergeQuantities() {

        cartService.add(username, 1L, 2);
        cartService.add(username, 1L, 3);

        assertEquals(5,
                cartService.getItems(username).get(1L));

        assertEquals(1,
                cartService.getItems(username).size());
    }

    @Test
    void testUpdateProduct() {

        cartService.add(username, 1L, 2);
        cartService.update(username, 1L, 4);

        assertEquals(4,
                cartService.getItems(username).get(1L));
    }

    @Test
    void testRemoveProduct() {

        cartService.add(username, 1L, 2);
        cartService.remove(username, 1L);

        assertFalse(
                cartService.getItems(username).containsKey(1L));
    }

    @Test
    void testRemoveNonexistentProduct() {

        cartService.add(username, 1L, 2);
        cartService.remove(username, 99L);

        assertEquals(1,
                cartService.getItems(username).size());

        assertEquals(2,
                cartService.getItems(username).get(1L));
    }

    @Test
    void testClearCart() {

        cartService.add(username, 1L, 2);
        cartService.add(username, 2L, 3);
        cartService.clear(username);

        assertTrue(cartService.getItems(username).isEmpty());
    }

    @Test
    void testInvalidAddQuantity() {

        assertThrows(IllegalArgumentException.class,
                () -> cartService.add(username, 1L, -1));

        assertTrue(cartService.getItems(username).isEmpty());
    }

    @Test
    void testInvalidUpdateQuantity() {

        cartService.add(username, 1L, 2);

        assertThrows(IllegalArgumentException.class,
                () -> cartService.update(username, 1L, 0));

        assertEquals(2,
                cartService.getItems(username).get(1L));
    }

    @Test
    void testCartSnapshot() {

        cartService.add(username, 1L, 2);

        Map<Long, Integer> snapshot =
                cartService.getItems(username);

        cartService.remove(username, 1L);

        assertEquals(2, snapshot.get(1L));

        assertTrue(cartService.getItems(username).isEmpty());
    }

    @Test
    void testSnapshotCannotBeModified() {

        cartService.add(username, 1L, 2);

        assertThrows(UnsupportedOperationException.class,
                () -> cartService.getItems(username)
                        .put(1L, 10));

        assertEquals(2,
                cartService.getItems(username).get(1L));
    }

    @Test
    void testSeparateUserCarts() {

        cartService.add(username, 1L, 2);
        cartService.add(secondUsername, 1L, 5);

        assertEquals(2,
                cartService.getItems(username).get(1L));

        assertEquals(5,
                cartService.getItems(secondUsername).get(1L));

        cartService.clear(username);

        assertTrue(cartService.getItems(username).isEmpty());

        assertEquals(5,
                cartService.getItems(secondUsername).get(1L));
    }

    @Test
    void testGetItemCount() {

        cartService.add(username, 1L, 2);
        cartService.add(username, 2L, 3);

        assertEquals(5,
                cartService.getItemCount(username));
    }

    @Test
    void testNewUserHasEmptyCart() {

        assertTrue(cartService.getItems(username).isEmpty());

        assertEquals(0,
                cartService.getItemCount(username));
    }

    @Test
    void testOnlyOneCartPerUser() {

        cartService.add(username, 1L, 2);

        Long cartId = savedCartRepository.findByUser(user)
                .orElseThrow().getId();

        cartService.add(username, 2L, 3);

        Long updatedCartId = savedCartRepository.findByUser(user)
                .orElseThrow().getId();

        assertEquals(cartId, updatedCartId);
    }

    @Test
    void testUnknownUserHasZeroCartCount() {

        assertEquals(0,
                cartService.getItemCount(
                        "unknown-" + UUID.randomUUID()));
    }
}