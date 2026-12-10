package com.SYSC4806.MiniShopifyApp.controller;

import java.util.List;
import com.SYSC4806.MiniShopifyApp.model.OrderItem;
import com.SYSC4806.MiniShopifyApp.model.Merchant;
import com.SYSC4806.MiniShopifyApp.model.Shop;
import com.SYSC4806.MiniShopifyApp.repository.OrderItemRepository;
import com.SYSC4806.MiniShopifyApp.repository.MerchantRepository;
import com.SYSC4806.MiniShopifyApp.repository.ProductRepository;
import com.SYSC4806.MiniShopifyApp.repository.ShopRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.SYSC4806.MiniShopifyApp.service.ProductService;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/merchant")
public class MerchantShopController {

    private final MerchantRepository merchantRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final ProductService productService;

    public MerchantShopController(MerchantRepository merchantRepository,
                                  OrderItemRepository orderItemRepository,
                                  ProductRepository productRepository,
                                  ShopRepository shopRepository,
                                  ProductService productService) {

        this.merchantRepository = merchantRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.productService = productService;
    }

    @GetMapping("/home")
    public String merchantHome(Authentication authentication, Model model) {
        Merchant merchant = requireMerchant(authentication);
        model.addAttribute("merchant", merchant);
        model.addAttribute("shops", shopRepository.findByMerchant_Id(merchant.getId()));
        return "merchant-home";
    }

    @GetMapping("/shops/new")
    public String showCreateShopForm(Authentication authentication, Model model) {
        model.addAttribute("shopForm", new ShopForm());
        model.addAttribute("merchant", requireMerchant(authentication));
        return "create-shop";
    }

    @PostMapping("/shops")
    public String createShop(@Valid @ModelAttribute("shopForm") ShopForm form,
                             BindingResult bindingResult,
                             Authentication authentication,
                             Model model) {
        Merchant merchant = requireMerchant(authentication);
        if (bindingResult.hasErrors()) {
            model.addAttribute("merchant", merchant);
            return "create-shop";
        }

        String shopName = form.getShopName().trim();
        if (shopRepository.existsByNameIgnoreCase(shopName)) {
            bindingResult.rejectValue("shopName", "duplicate", "A shop with this name already exists.");
            model.addAttribute("merchant", merchant);
            return "create-shop";
        }

        Shop shop = new Shop(shopName, form.getDescription().trim(),
                parseTags(form.getTagsString()), merchant);
        shopRepository.save(shop);
        return "redirect:/merchant/shops/" + shop.getId() + "/dashboard";
    }

    @GetMapping("/shops/{shopId}/dashboard")
    public String shopDashboard(@PathVariable Long shopId, Authentication authentication, Model model) {
        Shop shop = findOwnedShop(shopId, authentication);
        model.addAttribute("shop", shop);
        model.addAttribute("underStockThresholdProducts", productService.getLowStockProductsByShopId(shopId));
        return "shop-dashboard";
    }

    @GetMapping("/shops/{shopId}/sales")
    public String showShopSales(@PathVariable Long shopId, Authentication authentication, Model model) {
        Shop shop = findOwnedShop(shopId, authentication);
        List<OrderItem> sales = orderItemRepository.findByProduct_Shop_Id(shopId);
        double totalSales = 0;
        long totalUnits = 0;
        for (OrderItem item : sales) {
            totalSales += item.getPrice() * item.getQuantity();
            totalUnits += item.getQuantity();
        }
        model.addAttribute("shop", shop);
        model.addAttribute("sales", sales);
        model.addAttribute("totalSales", totalSales);
        model.addAttribute("totalUnits", totalUnits);
        return "shop-sales";
    }

    @GetMapping("/shops/{shopId}/edit")
    public String showEditShopForm(@PathVariable Long shopId, Authentication authentication, Model model) {
        Shop shop = findOwnedShop(shopId, authentication);
        EditShopForm form = new EditShopForm();
        form.setName(shop.getName());
        form.setDescription(shop.getDescription());
        form.setTagsString(String.join(", ", shop.getTags()));
        model.addAttribute("editShopForm", form);
        model.addAttribute("shopId", shopId);
        return "edit-shop";
    }

    @PostMapping("/shops/{shopId}/edit")
    public String editShop(@PathVariable Long shopId,
                           @Valid @ModelAttribute("editShopForm") EditShopForm form,
                           BindingResult bindingResult,
                           Authentication authentication,
                           Model model) {
        Shop shop = findOwnedShop(shopId, authentication);
        if (bindingResult.hasErrors()) {
            model.addAttribute("shopId", shopId);
            return "edit-shop";
        }

        String shopName = form.getName().trim();
        if (shopRepository.existsByNameIgnoreCaseAndIdNot(shopName, shopId)) {
            bindingResult.rejectValue("name", "duplicate", "A shop with this name already exists.");
            model.addAttribute("shopId", shopId);
            return "edit-shop";
        }

        shop.setName(shopName);
        shop.setDescription(form.getDescription().trim());
        shop.setTags(parseTags(form.getTagsString()));
        shopRepository.save(shop);
        return "redirect:/merchant/shops/" + shopId + "/dashboard";
    }

    @PostMapping("/shops/{shopId}/delete")
    public String deleteShop(@PathVariable Long shopId,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        Shop shop = findOwnedShop(shopId, authentication);
        if (orderItemRepository.existsByProduct_Shop_Id(shopId)) {
            redirectAttributes.addFlashAttribute("shopError",
                    "This shop can't be deleted because it has products in customer order history.");
            return "redirect:/merchant/shops/" + shopId + "/dashboard";
        }
        productRepository.deleteAll(productRepository.findByShop_Id(shopId));
        shopRepository.delete(shop);
        return "redirect:/merchant/home";
    }

    private Set<String> parseTags(String tagsString) {
        if (tagsString == null || tagsString.isBlank()) {
            return new HashSet<>();
        }
        return new HashSet<>(Arrays.stream(tagsString.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .collect(Collectors.toSet()));
    }

    private Merchant requireMerchant(Authentication authentication) {
        return merchantRepository.findByUser_UsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("A merchant account is required."));
    }

    private Shop findOwnedShop(Long shopId, Authentication authentication) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shop not found."));
        Merchant merchant = requireMerchant(authentication);
        if (!merchant.getId().equals(shop.getMerchant().getId())) {
            throw new AccessDeniedException("You do not own this shop.");
        }
        return shop;
    }
}
