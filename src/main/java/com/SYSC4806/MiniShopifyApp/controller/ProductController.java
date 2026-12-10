package com.SYSC4806.MiniShopifyApp.controller;

import com.SYSC4806.MiniShopifyApp.model.Product;
import com.SYSC4806.MiniShopifyApp.model.Shop;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.repository.ShopRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.web.server.ResponseStatusException;
import java.util.Set;

import org.springframework.ui.Model;
import org.springframework.dao.OptimisticLockingFailureException;
import java.util.Objects;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.SYSC4806.MiniShopifyApp.model.Merchant;
import com.SYSC4806.MiniShopifyApp.repository.MerchantRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.io.IOException;

@Controller
@RequestMapping("/merchant")
public class ProductController {

    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final MerchantRepository merchantRepository;

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/gif", "image/webp");

    public ProductController(ProductRepository productRepository, ShopRepository shopRepository, MerchantRepository merchantRepository) {
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.merchantRepository = merchantRepository;
    }

    @PostMapping("/shops/{shopId}/products")
    public String addProduct(@PathVariable Long shopId, @RequestParam String name, @RequestParam String description, @RequestParam double price, @RequestParam int inventory, @RequestParam("image") MultipartFile file, RedirectAttributes redirectAttributes) throws IOException {

        validateProduct(name, description, price, inventory);

        Shop shop = shopRepository.findById(shopId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shop not found"));
        String productName = name.trim();
        if (productRepository.existsByShop_IdAndNameIgnoreCase(shopId, productName)) {
            redirectAttributes.addFlashAttribute("productError",
                    "This shop already has a product with that name.");
            return redirectToDashboard(shopId);
        }

        Product product = new Product();
        product.setName(productName);
        product.setDescription(description);
        product.setPrice(price);
        product.setInventory(inventory);
        product.setShop(shop);

        updateProductImage(product, file);

        productRepository.save(product);

        return redirectToDashboard(shopId);
    }

    @GetMapping("/products/{id}/image")
    @ResponseBody
    public ResponseEntity<byte[]> getProductImage(@PathVariable Long id) {

        Product product = findProduct(id);

        if (product.getImageBytes() == null || product.getImageBytes().length == 0) {

            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        String contentType = product.getImageContentType();

        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(contentType));
        headers.set("X-Content-Type-Options", "nosniff");

        return new ResponseEntity<>(product.getImageBytes(), headers, HttpStatus.OK);
    }

    @GetMapping("/products/{id}/edit")
    public String showEditProductForm(@PathVariable Long id, Model model) {

        Product product = findProduct(id);
        model.addAttribute("product", product);
        return "edit-product";
    }

    @PostMapping("/products/{id}/edit")
    public String editProduct(@PathVariable Long id, @RequestParam String name, @RequestParam String description, @RequestParam double price, @RequestParam int inventory, @RequestParam Long version, @RequestParam(value = "image", required = false) MultipartFile file, RedirectAttributes redirectAttributes) throws IOException {

        validateProduct(name, description, price, inventory);
        Product product = findProduct(id);
        validateVersion(product, version);
        Long shopId = product.getShop().getId();
        String productName = name.trim();
        if (productRepository.existsByShop_IdAndNameIgnoreCaseAndIdNot(shopId, productName, id)) {
            redirectAttributes.addFlashAttribute("productError",
                    "This shop already has a product with that name.");
            return redirectToDashboard(shopId);
        }

        product.setName(productName);
        product.setDescription(description);
        product.setPrice(price);
        product.setInventory(inventory);

        updateProductImage(product, file);
        saveProduct(product);

        return redirectToDashboard(shopId);
    }

    @PostMapping("/products/{id}/delete")
    public String deleteProduct(@PathVariable Long id, @RequestParam Long version) {

        Product product = findProduct(id);
        validateVersion(product, version);
        Long shopId = product.getShop().getId();

        try {
            productRepository.delete(product);
            productRepository.flush();
        } catch (OptimisticLockingFailureException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product has been modified. Please refresh and try again.");
        }

        return redirectToDashboard(shopId);
    }

    @PostMapping("/products/{id}/stock")
    public String updateStock(@PathVariable Long id, @RequestParam int inventory, @RequestParam Long version) {

        if (inventory < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inventory cannot be negative.");
        }

        Product product = findProduct(id);
        validateVersion(product, version);
        Long shopId = product.getShop().getId();

        product.setInventory(inventory);
        saveProduct(product);

        return redirectToDashboard(shopId);
    }

    @PostMapping("/products/{id}/restock")
    public String restockProduct(@PathVariable Long id, @RequestParam int quantity, @RequestParam Long version, Authentication authentication) {

        if (quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Restock quantity must be positive.");
        }

        Product product = findProduct(id);
        validateOwnership(product, authentication);
        validateVersion(product, version);

        Long shopId = product.getShop().getId();

        if (quantity > Integer.MAX_VALUE - product.getInventory()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inventory limit exceeded.");
        }

        product.setInventory(product.getInventory() + quantity);
        saveProduct(product);
        return redirectToDashboard(shopId);
    }

    @PostMapping("/products/{id}/threshold")
    public String updateThreshold(@PathVariable Long id, @RequestParam int threshold, @RequestParam Long version, Authentication authentication) {

        if (threshold < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Threshold cannot be negative.");
        }

        Product product = findProduct(id);
        validateOwnership(product, authentication);
        validateVersion(product, version);
        Long shopId = product.getShop().getId();
        product.setThreshold(threshold);
        saveProduct(product);
        return redirectToDashboard(shopId);

    }

    // Helpers
    private void validateProduct(String name, String description, double price, int inventory) {

        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product name is required.");
        }

        if (description == null || description.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product description is required.");
        }

        if (!Double.isFinite(price) || price < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid product price.");
        }

        if (inventory < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inventory cannot be negative.");
        }
    }

    private void updateProductImage(Product product, MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            return;
        }

        String contentType = file.getContentType();

        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType)) {

            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported image format");
        }

        product.setImageBytes(file.getBytes());
        product.setImageContentType(contentType);
    }

    private String redirectToDashboard(Long shopId) {
        return "redirect:/merchant/shops/" + shopId + "/dashboard";
    }

    private void saveProduct(Product product) {

        try {
            productRepository.saveAndFlush(product);
        } catch (OptimisticLockingFailureException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product has been modified. Please refresh and try again.");
        }
    }

    private void validateVersion(Product product, Long version) {

        if (!Objects.equals(product.getVersion(), version)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product has been modified. Please refresh and try again.");
        }
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private void validateOwnership(Product product, Authentication authentication) {

        Merchant merchant = merchantRepository.findByUser_UsernameIgnoreCase(authentication.getName()).orElseThrow(() -> new AccessDeniedException("A merchant account is required."));

        if (!merchant.getId().equals(product.getShop().getMerchant().getId())) {
            throw new AccessDeniedException("You do not own this product.");
        }
    }

}