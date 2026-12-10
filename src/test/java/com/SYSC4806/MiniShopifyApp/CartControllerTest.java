package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.service.CartService;
import com.SYSC4806.MiniShopifyApp.controller.CartController;
import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class CartControllerTest {

    private MockMvc mockMvc;
    private CartService cartService;
    private ProductRepository productRepository;
    private Authentication authentication;

    private static final String USERNAME = "john";

    @BeforeEach
    void setUp() {

        cartService = mock(CartService.class);
        productRepository = mock(ProductRepository.class);
        authentication = mock(Authentication.class);

        when(authentication.getName()).thenReturn(USERNAME);

        when(cartService.getItems(USERNAME))
                .thenReturn(Map.of());

        Product product = new Product();
        product.setId(1L);
        product.setName("Laptop");
        product.setPrice(900);
        product.setInventory(5);

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));

        mockMvc = MockMvcBuilders.standaloneSetup(
                new CartController(cartService, productRepository)
        ).build();
    }

    @Test
    void testAddToCart() throws Exception {

        mockMvc.perform(post("/cart/add")
                        .principal(authentication)
                        .param("productId", "1")
                        .param("quantity", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).add(USERNAME, 1L, 2);
    }

    @Test
    void testAddSameProductTwice() throws Exception {

        when(cartService.getItems(USERNAME))
                .thenReturn(Map.of(1L, 2));

        mockMvc.perform(post("/cart/add")
                        .principal(authentication)
                        .param("productId", "1")
                        .param("quantity", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).add(USERNAME, 1L, 3);
    }

    @Test
    void testAddExceedsStock() throws Exception {

        when(cartService.getItems(USERNAME))
                .thenReturn(Map.of(1L, 3));

        mockMvc.perform(post("/cart/add")
                        .principal(authentication)
                        .param("productId", "1")
                        .param("quantity", "4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(
                        "error", "Not enough stock"));

        verify(cartService, never())
                .add(anyString(), anyLong(), anyInt());
    }

    @Test
    void testAddInvalidQuantity() throws Exception {

        mockMvc.perform(post("/cart/add")
                        .principal(authentication)
                        .param("productId", "1")
                        .param("quantity", "-2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(
                        "error", "Invalid quantity"));

        verify(cartService, never())
                .add(anyString(), anyLong(), anyInt());
    }

    @Test
    void testAddNonexistentProduct() throws Exception {

        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        mockMvc.perform(post("/cart/add")
                        .principal(authentication)
                        .param("productId", "99")
                        .param("quantity", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(
                        "error", "Product not found"));

        verify(cartService, never())
                .add(anyString(), anyLong(), anyInt());
    }

    @Test
    void testUpdateCart() throws Exception {

        when(cartService.getItems(USERNAME))
                .thenReturn(Map.of(1L, 2));

        mockMvc.perform(post("/cart/update")
                        .principal(authentication)
                        .param("productId", "1")
                        .param("quantity", "4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).update(USERNAME, 1L, 4);
    }

    @Test
    void testUpdateExceedsStock() throws Exception {

        when(cartService.getItems(USERNAME))
                .thenReturn(Map.of(1L, 2));

        mockMvc.perform(post("/cart/update")
                        .principal(authentication)
                        .param("productId", "1")
                        .param("quantity", "6"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(
                        "error", "Not enough stock"));

        verify(cartService, never())
                .update(anyString(), anyLong(), anyInt());
    }

    @Test
    void testRemoveFromCart() throws Exception {

        when(cartService.getItems(USERNAME))
                .thenReturn(Map.of(1L, 2));

        mockMvc.perform(post("/cart/remove")
                        .principal(authentication)
                        .param("productId", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).remove(USERNAME, 1L);
    }

    @Test
    void testAddSoldOutProduct() throws Exception {

        Product product = new Product();
        product.setId(2L);
        product.setName("Sold Out Laptop");
        product.setPrice(900);
        product.setInventory(0);

        when(productRepository.findById(2L)).thenReturn(Optional.of(product));

        mockMvc.perform(post("/cart/add").principal(authentication).param("productId", "2").param("quantity", "1")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/cart")).andExpect(flash().attribute("error", "Not enough stock"));

        verify(cartService, never()).add(anyString(), anyLong(), anyInt());
        verify(productRepository).findById(2L);

    }

}