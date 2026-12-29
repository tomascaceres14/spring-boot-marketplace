# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

LocalMarket is a multi-vendor marketplace REST API (Java 21, Spring Boot 3.2, MongoDB). It is a personal learning/portfolio project and is not deployed. All code is in `spring-backend/`; `readme.MD` has the endpoint list, data model and flow diagrams.

## Commands

Run from `spring-backend/`. `mvnw` is committed without the executable bit, so call it through `sh`.

```bash
sh ./mvnw spring-boot:run                                     # http://localhost:8080, Swagger at /swagger-ui/index.html
sh ./mvnw -DskipTests package                                 # build the jar
sh ./mvnw test                                                # all tests
sh ./mvnw test -Dtest=RestApiApplicationTests#createUser      # single test
```

No linter or formatter is configured.

The app and the `@SpringBootTest` context need these environment variables: `DATABASE_URI` (including the database name, e.g. `mongodb://localhost:27017/localmarket`), `JWT_SECRET_KEY`, `AWS_ACCESS_KEY`, `AWS_SECRET_KEY`, `AWS_REGION`. Dummy AWS values work unless images are uploaded or deleted. The context starts without a reachable MongoDB; only requests that hit it fail.

Load the sample categories from the repository root:

```bash
mongoimport --uri "<DATABASE_URI>" --collection categories --file test-data.json --jsonArray
```

## Architecture

Packages under `com.tomasdev.localmarket` are organized by feature, each with its own entity, repository, and service interface + `*ServiceImpl`. Controllers are organized by audience instead, so a feature's endpoints may not be in its package:

- `HomeController` (`/api/v1/home`): public catalog reads for products, shops, professionals and categories.
- `UserController` (`/api/v1/users`): also the cart and the customer side of orders.
- `ShopController` (`/api/v1/shops`): also product writes and the shop side of orders.
- `AdminController` (`/api/v1/admin`): everything admin, including categories. Hidden from Swagger.

**Two data stores.** Domain data is in MongoDB (`MongoRepository`). JPA with in-memory H2 is used only for `TokenBlacklist`, so revoked tokens are lost on restart.

**Identity comes from JWT claims.** Controllers pass the raw `Authorization` header to services, which call `JwtService.extractClaim(jwt, "<claim>")`. That method strips the `Bearer ` prefix itself and only decodes, without verifying. Access tokens carry `userId`, `role`, `username`, `cartId`, `shopId`; refresh tokens carry `id` and `role`. A missing claim yields `null`, not an error. Claims are fixed at issue time, so after creating a shop the user needs a new token to get `shopId` and the `OWNER` role.

**Authorization** is by URL pattern in `WebSecurityConfig`, not method annotations. Unmatched paths are `permitAll`, so a new route prefix is public until a rule is added.

**Errors.** Throw the exceptions in `exceptions/`; `GlobalExceptionHandler` maps them to responses. The JWT filter, entry point and access-denied handler forward to it through `HandlerExceptionResolver`. A new exception type needs a mapping there. Access denied returns 401, not 403.

**Checkout** (`ShopOrderServiceImpl.createOrder`) groups cart items by `shopId`, reduces stock, saves one `ShopOrder` per shop, then clears the cart. There is no transaction. Cart items copy the product's name, price and shop when added.

**ModelMapper** skips null properties, so `mapper.map(dto, entity)` is used for partial updates and cannot clear a field.

**References and derived fields.** Documents refer to each other by string ID, except `Shop.products`, a `@DocumentReference` list that `saveProduct` appends to separately. `seName` and `seTitle` are URL-friendly forms built with `StringUtils.normalizeToSearch` on creation. Category `node` codes encode the hierarchy by prefix (`A001B004` is a child of `A001`).

User-facing error messages and code comments are mostly in Spanish; the README is in English.

## Known issues

Current behavior that contradicts the README or the apparent intent. Remove entries as they are fixed.

- `JwtAuthFilter.shouldNotFilter` checks `BEST_MATCHING_PATTERN_ATTRIBUTE`, which is not set when the filter runs, so the filter is always skipped and protected endpoints return 401 even with a valid token.
- Services read claims that access tokens do not contain: `customerId` (`ShopOrderServiceImpl`) and `email` (`UserServiceImpl.changePassword`).
- Logout stores the token with its `Bearer ` prefix, but `authorizeToken` looks it up without it, so revocation does not match.
- `OWNER` is not allowed on `/api/v1/users/**`, so users lose cart and order access once they open a shop.
- Product update and delete do not check that the product belongs to the caller's shop.
- `ShopOrderRepository.findAllFiltered` matches both IDs exactly, so the default empty-string filter returns nothing.
- `ProfessionalController` has no endpoints and most `ProfessionalServiceImpl` methods return `null`.
- The only test, `RestApiApplicationTests.createUser`, fails: `MockMvc` is not `@Autowired`, and the body is sent with `toString()` instead of JSON.
