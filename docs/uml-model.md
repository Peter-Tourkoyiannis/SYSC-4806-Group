# UML Diagrams (Final)

These diagrams reflect the final state of `main` after Milestone 3. Getters and setters are omitted.

## Domain model

```mermaid
classDiagram

class User {
    <<Entity>>
    - Long id
    - String name
    - String username
    - String password
    - Role role
}

class Role {
    <<enumeration>>
    MERCHANT
    CUSTOMER
}

class Merchant {
    <<Entity>>
    - Long id
    - String name
    - User user
    - List~Shop~ shops
}

class Shop {
    <<Entity>>
    - Long id
    - String name
    - String description
    - Set~String~ tags
    - Merchant merchant
    - List~Product~ products
}

class Product {
    <<Entity>>
    - Long id
    - String name
    - String description
    - double price
    - int inventory
    - int threshold
    - Long version
    - byte[] imageBytes
    - String imageContentType
    - Shop shop
}

class SavedCart {
    <<Entity>>
    - Long id
    - User user
    - Map~Long, Integer~ items
}

class Order {
    <<Entity>>
    - Long id
    - LocalDateTime createdAt
    - double total
    - User user
    - List~OrderItem~ orderItems
    + addOrderItem(OrderItem item) void
}

class OrderItem {
    <<Entity>>
    - Long id
    - int quantity
    - double price
    - Product product
    - Order order
}

User --> Role
Merchant "0..1" -- "1" User : account
Merchant "1" *-- "0..*" Shop : owns
Shop "1" *-- "0..*" Product : contains
SavedCart "0..1" -- "1" User : belongs to
SavedCart ..> Product : product ids and quantities
User "1" -- "0..*" Order : places
Order "1" *-- "1..*" OrderItem : contains
OrderItem "0..*" --> "1" Product : purchased
```

Notes:
- `User.role` decides what an account can do. `MERCHANT` users get a linked `Merchant` record and can use `/merchant/**`.
- `SavedCart` is stored in the database, one per user, so a cart survives logout. Its items are stored in the `saved_cart_items` table.
- `OrderItem.price` is the unit price at the time of purchase, so later price changes don't affect past orders or sales reports.
- `Product.threshold` is the low-stock threshold (default 5). `Product.version` is a JPA `@Version` field for optimistic locking.

## Application layers

```mermaid
classDiagram
direction LR

class AccountController {
    <<Controller>>
    + login() String
    + registerForm(Model) String
    + register(RegisterForm, ...) String
}

class ShopController {
    <<Controller>>
    + listShops(String q, int page, String sort, Model) String
    + storefront(Long id, String q, int page, String sort, Model) String
    + productDetails(Long shopId, Long productId, Model) String
}

class MerchantShopController {
    <<Controller>>
    + merchantHome(Authentication, Model) String
    + createShop(ShopForm, ...) String
    + shopDashboard(Long shopId, Authentication, Model) String
    + showShopSales(Long shopId, Authentication, Model) String
    + editShop(Long shopId, EditShopForm, ...) String
    + deleteShop(Long shopId, Authentication, ...) String
}

class ProductController {
    <<Controller>>
    + addProduct(Long shopId, ..., MultipartFile image) String
    + getProductImage(Long id) ResponseEntity~byte[]~
    + editProduct(Long id, ..., Long version) String
    + deleteProduct(Long id, Long version) String
    + updateStock(...) String
    + restockProduct(...) String
    + updateThreshold(...) String
}

class CartController {
    <<Controller>>
    + viewCart(...) String
    + addToCart(Long productId, int quantity, ...) String
    + updateCart(Long productId, int quantity, ...) String
    + removeFromCart(Long productId, ...) String
}

class CheckoutController {
    <<Controller>>
    + showCheckout(...) String
    + placeOrder(...) String
    + showOrder(Long id, Model, Authentication) String
    + showOrderDetail(Long id, Model, Authentication) String
    + showOrderHistory(Model, Authentication) String
}

class CartService {
    <<Service>>
    + getItems(String username) Map~Long, Integer~
    + add(String username, Long productId, int qty) void
    + update(String username, Long productId, int qty) void
    + remove(String username, Long productId) void
    + getItemCount(String username) int
    + checkout(String username) Order
}

class CheckoutService {
    <<Service>>
    + checkoutCart(Map~Long, Integer~ cart, User user) Order
}

class ProductService {
    <<Service>>
    + getLowStockProductsByShopId(Long shopId) List~Product~
}

class UserRepository {
    <<Repository>>
    + findByUsernameIgnoreCase(String) Optional~User~
}
class MerchantRepository {
    <<Repository>>
    + findByUser_UsernameIgnoreCase(String) Optional~Merchant~
}
class ShopRepository {
    <<Repository>>
    + findByQ(String q, Pageable) Page~Shop~
}
class ProductRepository {
    <<Repository>>
    + findByShop_IdAndNameContainingIgnoreCaseAndInventoryGreaterThan(...) Page~Product~
    + findLowStockProductsByShopId(Long) List~Product~
}
class SavedCartRepository {
    <<Repository>>
    + findByUser(User) Optional~SavedCart~
}
class OrderRepository {
    <<Repository>>
    + findByUser(User) List~Order~
}
class OrderItemRepository {
    <<Repository>>
    + findByProduct_Shop_Id(Long) List~OrderItem~
    + existsByProduct_Shop_Id(Long) boolean
}

AccountController --> UserRepository
AccountController --> MerchantRepository
ShopController --> ShopRepository
ShopController --> ProductRepository
MerchantShopController --> MerchantRepository
MerchantShopController --> ShopRepository
MerchantShopController --> ProductRepository
MerchantShopController --> OrderItemRepository
MerchantShopController --> ProductService
ProductController --> ProductRepository
ProductController --> ShopRepository
ProductController --> MerchantRepository
CartController --> CartService
CartController --> ProductRepository
CheckoutController --> CartService
CheckoutController --> OrderRepository
CheckoutController --> ProductRepository
CheckoutController --> UserRepository
CartService --> SavedCartRepository
CartService --> UserRepository
CartService --> CheckoutService
CheckoutService --> ProductRepository
CheckoutService --> OrderRepository
ProductService --> ProductRepository
```

All repositories extend `JpaRepository<Entity, Long>`. `CheckoutService.checkoutCart` is `@Transactional`: it checks every item's stock, decrements inventory and saves the order with its items. If any check fails, nothing is saved.

Supporting classes not shown: `SecurityConfig`, `AppUserDetailsService` and `AppAccessDeniedHandler` (Spring Security), plus `CartModelAdvice` and `CurrentUserModelAdvice`, which add the cart count and username to every page for the navbar.

## Routes

`/login` and `/register` are public. Every other route requires login, and `/merchant/**` requires the `MERCHANT` role. The only exception is product images, which any logged-in user can load.

| Controller | Method | Path | Purpose |
|---|---|---|---|
| AccountController | GET | `/login` | Login form |
| AccountController | GET / POST | `/register` | Register as a customer or merchant |
| HomeController | GET | `/` | Landing page |
| ShopController | GET | `/shops?q=&page=&sort=` | Browse shops: search by name or tag, sort, 9 per page |
| ShopController | GET | `/shops/{id}?q=&page=&sort=` | Storefront: in-stock products, search, sort by name or price, 9 per page |
| ShopController | GET | `/shops/{shopId}/products/{productId}` | Product details |
| CartController | GET | `/cart` | View saved cart |
| CartController | POST | `/cart/add`, `/cart/update`, `/cart/remove` | Change cart contents |
| CheckoutController | GET / POST | `/checkout` | Review cart / place order |
| CheckoutController | GET | `/orders` | My order history |
| CheckoutController | GET | `/orders/{id}` | Order confirmation (owner only) |
| CheckoutController | GET | `/orders/{id}/detail` | Itemized order details (owner only) |
| MerchantShopController | GET | `/merchant/home` | Merchant's shops |
| MerchantShopController | GET / POST | `/merchant/shops/new`, `/merchant/shops` | Create shop |
| MerchantShopController | GET | `/merchant/shops/{shopId}/dashboard` | Products, inventory and low-stock panel |
| MerchantShopController | GET | `/merchant/shops/{shopId}/sales` | Sales report for an owned shop |
| MerchantShopController | GET / POST | `/merchant/shops/{shopId}/edit` | Edit shop |
| MerchantShopController | POST | `/merchant/shops/{shopId}/delete` | Delete shop (blocked if it has orders) |
| ProductController | POST | `/merchant/shops/{shopId}/products` | Add product with image |
| ProductController | GET | `/merchant/products/{id}/image` | Serve product image |
| ProductController | GET / POST | `/merchant/products/{id}/edit` | Edit product |
| ProductController | POST | `/merchant/products/{id}/delete` | Delete product |
| ProductController | POST | `/merchant/products/{id}/stock`, `/restock`, `/threshold` | Set stock, restock, set low-stock threshold |
| AccessDeniedController | GET | `/access-denied` | Shown when a role check fails |
