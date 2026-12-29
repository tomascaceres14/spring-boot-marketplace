# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

LocalMarket is a multi-vendor marketplace REST API (Java 21, Spring Boot 3.2, MongoDB). It is a personal learning/portfolio project and is not deployed. All code is in `spring-backend/`; `readme.MD` has the endpoint list, data model and flow diagrams.

## Commands

Run from `spring-backend/`.

```bash
./mvnw spring-boot:run                                    # http://localhost:8080, Swagger at /swagger-ui/index.html
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run         # ERASES the local database and loads sample data on every start
./mvnw -DskipTests package                                # build the jar
./mvnw test                                               # all tests, needs Docker running
./mvnw test -DexcludedGroups=integration                  # unit tests only, no Docker
./mvnw test -Dtest=CheckoutTest#emptyCartCannotBeCheckedOut   # single test
```

No linter or formatter is configured.

The app needs these environment variables: `DATABASE_URI` (including the database name, e.g. `mongodb://localhost:27017/localmarket`), `JWT_SECRET_KEY`, `AWS_ACCESS_KEY`, `AWS_SECRET_KEY`, `AWS_REGION`. Dummy AWS values work unless images are uploaded or deleted. The context starts without a reachable MongoDB; only requests that hit it fail. Tests need no variables.

## Architecture

Packages under `com.tomasdev.localmarket` are organized by feature, each with its own entity, repository, and service interface + `*ServiceImpl`. Controllers are organized by audience instead, so a feature's endpoints may not be in its package:

- `HomeController` (`/api/v1/home`): public catalog reads for products, shops, professionals and categories.
- `UserController` (`/api/v1/users`): also the cart and the customer side of orders.
- `ShopController` (`/api/v1/shops`): also product writes and the shop side of orders.
- `AdminController` (`/api/v1/admin`): everything admin, including categories. Hidden from Swagger.

**Two data stores.** Domain data is in MongoDB (`MongoRepository`). JPA with in-memory H2 is used only for `TokenBlacklist`, so revoked tokens are lost on restart.

**Identity.** `JwtAuthFilter` verifies the access token, loads the `User` from MongoDB on every request and exposes an `AuthenticatedUser`, which controllers receive with `@AuthenticationPrincipal` and pass to services as plain IDs. Never take identity or permissions from token claims: `role` and `username` are in the token only for clients. The filter skips `/api/v1/auth/**`, where `AuthServiceImpl` verifies tokens itself. Access and refresh tokens differ by the `type` claim, and refresh tokens are single use. Tokens also carry the user's `tokenVersion`; changing the password increments it, which invalidates every earlier token. Always check a `VerifiedToken` against its user with `isValidFor`. Users with a status other than `User.ACTIVE` are rejected everywhere.

**Authorization** is by URL pattern in `WebSecurityConfig`, not method annotations. Unmatched paths are denied, so a new route prefix needs a rule and a row in `RoleAccessTest`. Ownership is checked in services (`ProductServiceImpl.findShopProduct`).

**Errors.** Throw the exceptions in `exceptions/`; `GlobalExceptionHandler` maps them to responses. The JWT filter, entry point and access-denied handler forward to it through `HandlerExceptionResolver`. A new exception type needs a mapping there. Bad or missing tokens return 401, wrong role or owner 403.

**Checkout** (`ShopOrderServiceImpl.createOrder`) reserves stock item by item, saves one `ShopOrder` per shop, then clears the cart. There is no transaction: on failure it deletes the saved orders and restores the stock. `reduceStock` checks and decrements in one atomic update. Cart items copy the product's name, price and shop when added.

**ModelMapper** only maps identical property names (`STRICT`; looser strategies copied `categoryId` into `productId`) and skips null properties, so `mapper.map(dto, entity)` is used for partial updates and cannot clear a field.

**References and derived fields.** Documents refer to each other by string ID, except `Shop.products`, a `@DocumentReference` list of `ObjectId`s that `ShopServiceImpl` updates when products are created or deleted. References stored as strings are silently not resolved. `seName` and `seTitle` are URL-friendly forms built with `StringUtils.normalizeToSearch` on creation. Category `node` codes encode the hierarchy by prefix (`A001B004` is a child of `A001`).

**Dev data.** `dev/DevDataSeeder` runs only with the `dev` profile and refuses non-local databases. It creates data through the services, so update it when the model changes.

**Tests.** Integration tests extend `AbstractIntegrationTest`, which provides a MongoDB container, a mocked `AmazonS3Service`, clean collections per test, and helpers that register users through the real endpoints. Surefire runs classes in two processes, each with its own container.

User-facing error messages and code comments are mostly in Spanish; the README is in English.

## Status and next steps

As of 2026-12-29, sign-up, sessions, roles, catalog, shops, products, cart, checkout, orders and admin endpoints work and are covered by tests. Professionals are only a data model and stubs.

Known issues:

- `ProfessionalController` has no endpoints and most `ProfessionalServiceImpl` methods return `null`. `GET /home/professionals` returns an empty body.
- Revoked tokens are lost on restart, because H2 is in memory. This was a deliberate choice for now.
- Registration requires `username`, but `UserServiceImpl.register` replaces it with the first and last name.

Suggested next steps, in order (update this section as they are done):

1. Implement the professionals feature: create, edit, delete with ownership checks, and public listing. Follow the product code and add its routes to `RoleAccessTest`.
2. Decide what `username` is for, then either keep the submitted value or stop requiring it.
3. From `spring-backend/TODO.md`: local disk image storage behind `AmazonS3Service`, so images work without AWS, and moving revoked tokens from H2 to Redis.
4. Rate limit login attempts.
