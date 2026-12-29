# 🛒 LocalMarket

LocalMarket is a REST API for a multi-vendor marketplace. Shops and professionals publish what they offer, and users buy products from several shops with a single cart. It is built with **Spring Boot** and **MongoDB**.

> [!NOTE]
> **This is a personal project, built for learning and as part of my portfolio.** It is not a commercial product, it is not deployed anywhere, and it is not intended for production use.

## Contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Data model](#data-model)
- [How it works](#how-it-works)
- [API](#api)
- [Getting started](#getting-started)
- [Repository structure](#repository-structure)

## Features

**Visitors**
- Browse products, shops, professionals and categories without an account.
- Search products by name and category, with paginated results.
- View a shop's public profile through a readable URL (`/shops/my-shop`).

**Users**
- Sign up, log in, log out, refresh the session and change the password.
- Add products to the cart, remove them one unit at a time or entirely, and empty the cart.
- Buy from several shops at once: the cart is split into one order per shop.
- View their order history.
- Open their own shop.

**Shop owners**
- Customize the shop with a name, description, three colors, a profile image and a banner.
- Create, edit and delete products, with free-form attributes and up to 5 images.
- View incoming orders and filter them by customer.

**Professionals**
- Offer services with a title, description, price, category, tags and images.

**Administrators**
- Manage users, their status and their roles.
- Manage the category tree.
- Oversee shops, products and orders across the platform.

## Tech stack

| Area | Tools |
|---|---|
| Core | Java 21, Spring Boot 3.2, Spring Web, Spring Validation |
| Security | Spring Security, JWT (`java-jwt`), BCrypt |
| Data | MongoDB (domain), in-memory H2 with JPA (revoked tokens) |
| Images | Amazon S3 |
| Documentation | OpenAPI / Swagger UI (springdoc) |
| Utilities | Lombok, ModelMapper |

## Architecture

The application is a **monolith organized by feature**: each package (`cart`, `orders`, `product`, `shop`...) holds its own classes. Within each one, the classic layers are kept separate: controller, service and repository.

```mermaid
flowchart TB
    client["API client"]

    subgraph api["REST API · Spring Boot"]
        direction TB
        sec["Security<br/>JWT filter and role rules"]
        ctrl["Controllers<br/>Auth · Home · Users · Shops · Professionals · Admin"]
        svc["Services<br/>business rules"]
        repo["Repositories<br/>Spring Data"]
        err["Global error handling"]
        sec --> ctrl --> svc --> repo
        sec -.-> err
        ctrl -.-> err
    end

    mongo[("MongoDB<br/>marketplace data")]
    h2[("H2<br/>revoked tokens")]
    s3[("Amazon S3<br/>images")]

    client -->|"HTTP + JWT"| sec
    repo --> mongo
    repo --> h2
    svc --> s3
```

- **Controllers** receive the HTTP request and delegate to the services.
- **Services** contain the business rules. Domain services are defined by an interface and its implementation.
- **Repositories** access the data through Spring Data.
- **DTOs** define the input and output data for sign-up, login, product creation and the public shop view.

## Data model

The main entities are MongoDB documents that reference each other by ID. Objects that only make sense inside another one, such as cart items or addresses, are embedded.

```mermaid
erDiagram
    USER ||--|| CART : "has"
    USER ||--o| SHOP : "owns"
    USER ||--o{ PROFESSIONAL : "offers services as"
    USER ||--o{ SHOP_ORDER : "places"
    SHOP ||--o{ PRODUCT : "sells"
    SHOP ||--o{ SHOP_ORDER : "receives"
    CATEGORY ||--o{ PRODUCT : "classifies"
    CATEGORY ||--o{ PROFESSIONAL : "classifies"
    CART ||--o{ CART_ITEM : "embeds"
    SHOP_ORDER ||--|{ CART_ITEM : "embeds"
    PRODUCT ||--o{ CART_ITEM : "is added as"
    PRODUCT ||--o{ PRODUCT_ATTRIBUTE : "embeds"
    USER ||--o| ADDRESS : "embeds"
    SHOP_ORDER ||--o| ADDRESS : "embeds"

    USER {
        string id PK
        string email
        string password "BCrypt hash"
        string role "USER, OWNER or ADMIN"
        int status
        string cartId FK
        string shopId FK
    }
    SHOP {
        string id PK
        string name UK
        string seName UK "URL-friendly name"
        string ownerId FK
        list products FK
        double rating
    }
    PRODUCT {
        string productId PK
        string title
        double price
        int stock
        list images
        string categoryId FK
        string shopId FK
    }
    PROFESSIONAL {
        string id PK
        string title
        double price
        list tags
        string categoryId FK
        string userId FK
    }
    CATEGORY {
        string categoryId PK
        string name
        string node UK "position in the tree"
    }
    CART {
        string cartId PK
        string customerId FK
        double totalPrice
    }
    CART_ITEM {
        string productId FK
        string shopId FK
        string name
        int quantity
        double itemPrice
    }
    SHOP_ORDER {
        string shopOrderId PK
        string customerId FK
        string shopId FK
        string paymentMethod
        string shippingMethod
        int status
        double totalPrice
    }
    PRODUCT_ATTRIBUTE {
        string type
        string value
    }
    ADDRESS {
        string street
        string buildingNumber
        string city
        string country
        string zipCode
    }
```

The diagram shows the most relevant fields. `TokenBlacklist`, an H2 table of revoked tokens, stands apart and has no relationship with the rest of the model.

## How it works

### From cart to orders

Each cart item stores the product's name, price and shop at the moment it is added. At checkout, items are grouped by shop and each group becomes a separate order.

```mermaid
sequenceDiagram
    actor U as User
    participant C as UserController
    participant O as ShopOrderService
    participant K as CartService
    participant P as ProductService
    participant DB as MongoDB

    U->>C: POST /api/v1/users/orders
    C->>O: createOrder
    O->>K: get the cart
    K-->>O: items from several shops
    O->>O: group items by shop
    loop for each shop
        O->>P: reduce stock
        O->>DB: save the order
    end
    O->>K: empty the cart
    O-->>C: list of orders
    C-->>U: 201 Created
```

### Authentication and roles

The API is stateless. On sign-up or login, the user receives an access token and a refresh token, and sends the first one in the `Authorization: Bearer <token>` header. Each request checks the token and then loads the user from the database, so role changes and blocked accounts apply immediately. Refresh tokens work once. Changing the password ends every session, including the current one, so the user has to log in again. On logout, the access token is revoked, along with the refresh token if it is sent in the body as `{"refreshToken": "..."}`. Revoked tokens are kept in memory, so restarting the application forgets them.

A missing or invalid token returns `401`, and a role without permission returns `403`.

| Role | Description |
|---|---|
| `USER` | Initial role of every new account. |
| `OWNER` | Assigned automatically when a shop is created. Can also buy like a `USER`, and only manages the products of their own shop. |
| `ADMIN` | Access to the administration endpoints. |

### Category tree

Each category has a `node` code that marks its position. For example, `A001` is "Patio y jardín" (garden) and `A001B004` is "Piscinas" (pools), one of its subcategories. A subcategory's code therefore already contains its parent's. [`categories.json`](spring-backend/src/main/resources/dev/categories.json) includes 58 categories, in Spanish.

### Images

Images are uploaded to Amazon S3 under a unique name, and the database stores only their URL. The storage service sits behind its own interface, so the provider can be swapped without changing the product logic.

### Error handling

A single `GlobalExceptionHandler` turns exceptions into HTTP responses, most of them in the standard `ProblemDetail` format. Security errors go through the same place, so they need no separate treatment.

## API

With the application running, interactive documentation is available at `http://localhost:8080/swagger-ui/index.html`. The administration endpoints are not listed there.

<details>
<summary><strong>Show all endpoints</strong></summary>

All paths start with `/api/v1`.

#### Authentication · public

| Method | Path | Description |
|---|---|---|
| `POST` | `/auth/register` | Create an account |
| `POST` | `/auth/login` | Log in |
| `POST` | `/auth/logout` | Log out |
| `POST` | `/auth/refresh-token` | Refresh the tokens |

#### Catalog · public

| Method | Path | Description |
|---|---|---|
| `GET` | `/home/products` | List products |
| `GET` | `/home/products/{id}` | Get a product |
| `GET` | `/home/products/search` | Search by name and category |
| `GET` | `/home/shops` | List shops |
| `GET` | `/home/shops/{seName}` | Get a shop |
| `GET` | `/home/professionals` | List professionals |
| `GET` | `/home/categories` | List categories |

#### Account, cart and purchases · `USER`, `OWNER`, `ADMIN`

| Method | Path | Description |
|---|---|---|
| `POST` | `/users/password` | Change the password and end every session |
| `GET` | `/users/cart` | View the cart |
| `POST` | `/users/cart` | Add a product |
| `DELETE` | `/users/cart` | Empty the cart |
| `DELETE` | `/users/cart/{productId}` | Remove a product (`?unit=true` removes one unit) |
| `GET` | `/users/orders` | View my orders |
| `POST` | `/users/orders` | Check out |

#### Shops · `OWNER` (creating a shop: `USER`)

| Method | Path | Description |
|---|---|---|
| `POST` | `/shops` | Create a shop |
| `POST` | `/shops/products` | Publish a product with images |
| `PUT` | `/shops/products/{id}` | Edit a product |
| `DELETE` | `/shops/products/{id}` | Delete a product |
| `GET` | `/shops/orders` | View incoming orders |

#### Administration · `ADMIN`

| Method | Path | Description |
|---|---|---|
| `GET` | `/admin/customers` | List users |
| `GET` | `/admin/customers/{email}` | Find a user by email |
| `PATCH` | `/admin/customers/{id}/status` | Block a user, or set the status sent as `{"status": 1}` (`1` is active) |
| `PATCH` | `/admin/customers/{id}/role` | Change a user's role |
| `GET` | `/admin/shops` | List shops |
| `GET` | `/admin/shops/{seName}` | Get a shop |
| `GET` | `/admin/products` | Search products |
| `DELETE` | `/admin/products/{id}` | Delete a product |
| `GET` | `/admin/products/categories` | List categories |
| `POST` | `/admin/products/categories` | Create a category |
| `GET` | `/admin/products/categories/{node}` | Find a category by its code |
| `PUT` | `/admin/products/categories/{id}` | Edit a category |
| `DELETE` | `/admin/products/categories/{id}` | Delete a category |
| `GET` | `/admin/orders` | List orders by customer and shop |
| `DELETE` | `/admin/orders/{id}` | Delete an order |

</details>

## Getting started

### Requirements

- JDK 21
- A MongoDB database
- An Amazon S3 bucket named `localmarket`, or whatever name is set in `application.properties`. It is only needed to upload and delete images.

### Configuration

Set these environment variables:

| Variable | Value |
|---|---|
| `DATABASE_URI` | MongoDB connection URI, including the database name, such as `mongodb://localhost:27017/localmarket` |
| `JWT_SECRET_KEY` | Key used to sign the tokens |
| `AWS_ACCESS_KEY` | AWS access key |
| `AWS_SECRET_KEY` | AWS secret key |
| `AWS_REGION` | Bucket region, such as `us-east-1` |

The AWS variables are required at startup, but they can hold dummy values if you don't use images.

### Run

```bash
cd spring-backend
./mvnw spring-boot:run
```

The API is available at `http://localhost:8080`.

The database is kept between restarts. To load only the sample categories, run this from the repository root. It requires the [MongoDB Database Tools](https://www.mongodb.com/docs/database-tools/).

```bash
mongoimport --uri "<DATABASE_URI>" --collection categories --file spring-backend/src/main/resources/dev/categories.json --jsonArray
```

### Sample data

The `dev` profile starts with a fresh set of users, shops, products, carts and orders:

```bash
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

> [!WARNING]
> With this profile, **every start erases the database** and loads the data again. It only runs against `localhost`.

The password for every account is `localmarket`.

| Account | Role |
|---|---|
| `admin@localmarket.test` | `ADMIN` |
| `olga@`, `oscar@`, `oriol@localmarket.test` | `OWNER`, each with a shop |
| `carla@`, `cesar@localmarket.test` | `USER`, with orders |
| `clara@localmarket.test` | `USER`, with a filled cart |
| `cris@localmarket.test` | `USER`, no activity |
| `bruno@localmarket.test` | `USER`, blocked |

### Tests

```bash
./mvnw test                                  # everything, needs Docker running
./mvnw test -DexcludedGroups=integration     # unit tests only, no Docker
```

Integration tests start the application against a temporary MongoDB container.

## Repository structure

```text
└── spring-backend/           REST API
    └── src/main/java/com/tomasdev/localmarket/
        ├── admin/            Administration endpoints
        ├── auth/             Sign-up, login and session
        ├── cart/             Shopping cart
        ├── config/           Security, CORS, S3 and OpenAPI
        ├── dev/              Sample data for the dev profile
        ├── exceptions/       Exceptions and global error handling
        ├── home/             Public catalog
        ├── images/           S3 storage
        ├── orders/           Orders
        ├── product/          Products and categories
        ├── professional/     Professional services
        ├── security/         Roles and JWT
        ├── shop/             Shops
        ├── users/            Users
        └── utils/            Utilities
```

## Author

**Tomás Alegría Cáceres** · [@tomascaceres14](https://github.com/tomascaceres14)
