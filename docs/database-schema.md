# Database Schema (Final)

This logical schema matches the JPA entities on `main`. Hibernate generates the tables from those mappings, so exact SQL column types differ between H2 (local and tests) and PostgreSQL (Azure).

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
        VARCHAR password "BCrypt hash"
        VARCHAR role "MERCHANT or CUSTOMER"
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
        INTEGER threshold "default 5"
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
        DOUBLE price "unit price at purchase"
        BIGINT product_id FK
        BIGINT order_id FK
    }
```

## Relationships

- **User → Merchant:** A user with the `MERCHANT` role has exactly one merchant record (`merchants.user_id`, unique).
- **User → SavedCart:** Each user has at most one saved cart (`saved_carts.user_id`, unique). It is created the first time the user's cart is used.
- **User → Order:** A user can place many orders (`orders.user_id`). Orders placed before login was added have no user and don't appear in anyone's history.
- **Merchant → Shop → Product:** A merchant owns many shops, and a shop contains many products. Deleting a shop deletes its products, but deletion is blocked if any of its products appear in an order.
- **Shop → Tags:** Tags are stored in the `shop_tags` element-collection table.
- **SavedCart → items:** `saved_cart_items` maps a product ID to a quantity. `product_id` is a plain column, not a foreign key.
- **Order → OrderItem:** An order has one or more items (`order_items.order_id`). Items are saved with the order through `CascadeType.PERSIST`.
- **Product → OrderItem:** Each item references the product bought (`order_items.product_id`).

## Behaviour notes

- **Checkout:** `CheckoutService.checkoutCart` is `@Transactional`. It validates stock for every item, reduces `products.inventory`, and saves the order and its items together. If validation fails, nothing is saved and the cart is kept.
- **Purchase-time prices:** `order_items.price` stores the unit price when the order was placed. Order history and merchant sales use this value, not the current product price.
- **Sold-out products:** Products with `inventory = 0` are hidden from storefronts and can't be added to a cart.
- **Low stock:** Products with `inventory <= threshold` appear in the merchant's low-stock panel.
- **Optimistic locking:** `products.version` is a JPA `@Version` column, so concurrent edits to the same product are detected instead of overwritten.

**Migration note:** Azure runs with `ddl-auto=update`, which can't add a `NOT NULL` column to a table that already has rows. When `products.version` was added, it had to be added manually with `ALTER TABLE products ADD COLUMN IF NOT EXISTS version bigint; UPDATE products SET version = 0 WHERE version IS NULL;`.
