# Mini-Shopify

Mini-Shopify is a Spring Boot web application built for SYSC 4806. Merchants register, create shops and manage products and inventory. Customers register, browse and search shops, keep a saved cart, check out, and see their order history.

**Live app:** [Mini-Shopify on Azure](https://4806-group-project-ebexg9h8ckanc0ar.canadacentral-01.azurewebsites.net/)

## Milestones

**Milestone 1:** Merchant and shop creation, persistence, shop listings, and search by name or tag.

**Milestone 2:** Product management with images, product detail pages, shopping cart, transactional checkout with inventory updates, order confirmation, and expanded tests.

**Milestone 3 (final):**
- Login and registration with Spring Security, with separate merchant and customer roles.
- A saved cart stored in the database per user, so it survives logout.
- Customer order history with itemized order details, plus a per-shop sales report for merchants.
- Inventory tools: restocking, a low-stock threshold per product, and sold-out products hidden from storefronts.
- Paging and sorting on the shop list, plus search, sorting and paging inside each storefront.
- Shop deletion, and custom 404 and 500 error pages.

## Features

### Accounts and security
- Register as a **customer** or a **merchant**. Passwords are stored as BCrypt hashes.
- Every page except `/login` and `/register` requires login. Merchant pages (`/merchant/**`) require the merchant role.
- Merchants can only manage, view sales for, or delete their own shops. Customers can only view their own orders.

### Merchants
- Create, edit and delete shops, with a description and tags. A shop that appears in any order can't be deleted.
- Add, edit and delete products, with JPEG, PNG, GIF or WebP images.
- Set stock directly, restock by a quantity, and set a low-stock threshold (default 5). Low-stock products are listed on the dashboard.
- View a sales report for each shop: items sold, quantities, and revenue calculated from purchase-time prices.
- Products use a JPA `@Version` field, so conflicting edits are detected.

### Customers
- Browse shops nine per page, sorted by name (A–Z or Z–A), latest or oldest. Search matches partial shop names or tags, ignoring case. Clicking a tag searches for it.
- Within a storefront, search products by name and sort by name or price, nine per page. Sold-out products are hidden.
- View product details, add items to the cart, update quantities or remove items. The cart count shows in the navbar.
- Check out after stock is validated. The order is saved, inventory goes down, and the cart is cleared. If validation fails, nothing is saved and the cart is kept.
- View past orders and each order's items and prices.

**Note:** Checkout is simulated. There is no payment gateway.

## Design

### Domain model (UML)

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
class Merchant {
    <<Entity>>
    - Long id
    - String name
    - User user
}
class Shop {
    <<Entity>>
    - Long id
    - String name
    - String description
    - Set~String~ tags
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
}
class SavedCart {
    <<Entity>>
    - Long id
    - Map~Long, Integer~ items
}
class Order {
    <<Entity>>
    - Long id
    - LocalDateTime createdAt
    - double total
    + addOrderItem(OrderItem item) void
}
class OrderItem {
    <<Entity>>
    - Long id
    - int quantity
    - double price
}

Merchant "0..1" -- "1" User : account
Merchant "1" *-- "0..*" Shop : owns
Shop "1" *-- "0..*" Product : contains
SavedCart "0..1" -- "1" User : belongs to
SavedCart ..> Product : product ids and quantities
User "1" -- "0..*" Order : places
Order "1" *-- "1..*" OrderItem : contains
OrderItem "0..*" --> "1" Product : purchased
```

### Database schema

```mermaid
erDiagram
    USERS ||--o| MERCHANTS : "merchant account"
    USERS ||--o| SAVED_CARTS : has
    USERS |o--o{ ORDERS : places
    MERCHANTS ||--o{ SHOPS : owns
    SHOPS ||--o{ SHOP_TAGS : has
    SHOPS ||--o{ PRODUCTS : contains
    SAVED_CARTS ||--o{ SAVED_CART_ITEMS : contains
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : "appears in"

    USERS {
        BIGINT id PK
        VARCHAR name
        VARCHAR username UK
        VARCHAR password
        VARCHAR role
    }
    MERCHANTS {
        BIGINT id PK
        VARCHAR name
        BIGINT user_id FK,UK
    }
    SHOPS {
        BIGINT id PK
        VARCHAR name
        VARCHAR description
        BIGINT merchant_id FK
    }
    SHOP_TAGS {
        BIGINT shop_id FK
        VARCHAR tag
    }
    PRODUCTS {
        BIGINT id PK
        VARCHAR name
        VARCHAR description
        DOUBLE price
        INTEGER inventory
        INTEGER threshold
        BIGINT version
        BINARY image_bytes
        VARCHAR image_content_type
        BIGINT shop_id FK
    }
    SAVED_CARTS {
        BIGINT id PK
        BIGINT user_id FK,UK
    }
    SAVED_CART_ITEMS {
        BIGINT cart_id FK
        BIGINT product_id
        INTEGER quantity
    }
    ORDERS {
        BIGINT id PK
        TIMESTAMP created_at
        DOUBLE total
        BIGINT user_id FK
    }
    ORDER_ITEMS {
        BIGINT id PK
        INTEGER quantity
        DOUBLE price
        BIGINT product_id FK
        BIGINT order_id FK
    }
```

`order_items.price` stores the unit price at the time of purchase, so order history and sales reports don't change when a merchant edits a price later.

More detail is in the docs folder:
- [UML](./docs/uml-model.md): the domain model with notes, the controller/service/repository layers, and the full route table.
- [Database schema](./docs/database-schema.md): relationships and behaviour notes for each table.

### Checkout

`CheckoutService.checkoutCart()` is `@Transactional`. It validates every cart item (the product exists, the quantity is valid, and there's enough stock), then creates the `Order` and its `OrderItem`s, calculates the total and reduces inventory, all in one transaction. The saved cart is cleared only after checkout succeeds.

## Technology

- **Java 21**, **Spring Boot 4.1.2**
- Spring MVC, Thymeleaf and Bootstrap 5 for the web interface
- Spring Security for login and roles
- Spring Data JPA / Hibernate for persistence
- H2 for local development and tests, PostgreSQL on Azure
- Maven Wrapper (`mvnw` / `mvnw.cmd`)

## Running locally

**Prerequisite:** JDK 21.

```bash
git clone https://github.com/Peter-Tourkoyiannis/SYSC-4806-Group.git
cd SYSC-4806-Group
```

Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
./mvnw spring-boot:run
```

Open **http://localhost:8080/**, register an account (choose Merchant to sell or Customer to shop), and log in. The local H2 database is in memory, so accounts and data are lost when the app restarts. If you're still logged in from a previous run, log out or clear cookies for `localhost`.

## Tests

The JUnit and Spring Boot tests cover repositories, merchant and shop flows, products and inventory tools, the cart service and controller, checkout (success, insufficient stock, empty cart), order history and sales access rules, and error pages.

```powershell
.\mvnw.cmd test
```

```bash
./mvnw test
```

## CI and deployment

GitHub Actions runs the tests on pushes and pull requests to `main`. Pushes to `main` build the JAR and deploy it to Azure App Service.

On Azure the `prod` profile uses PostgreSQL and reads `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` from environment variables. Hibernate runs with `ddl-auto=update`. New non-null columns on tables that already have data may need a manual `ALTER TABLE` (see the [schema doc](./docs/database-schema.md)).

## Team

Project tasks and milestone tracking are on the repository's GitHub Issues and Project board.
