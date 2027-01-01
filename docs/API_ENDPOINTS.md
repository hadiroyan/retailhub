# API Endpoints

This document lists the available REST API endpoints in RetailHub.

Base URL:
[http://localhost:8080](http://localhost:8080)

List endpoints accept `page` (from 0) and `size` (1 to 100). Values out of range return 400.

---

## Authentication

| Method | Endpoint                      | Description                      |
| ------ | ----------------------------- | -------------------------------- |
| POST   | `/api/auth/login`             | User login. 401 for 15 minutes after 10 failed attempts |
| POST   | `/api/auth/register-customer` | Register new customer            |
| POST   | `/api/auth/register-owner`    | Register new store owner         |
| GET    | `/api/auth/me`                | Get currently authenticated user |
| POST   | `/api/auth/change-password`   | Change password (authenticated), ends every session of the user |
| POST   | `/api/auth/logout`            | Logout, the token is no longer accepted |
| PUT    | `/api/auth/me`                | Update current user profile      |
| DELETE | `/api/auth/me`                | Delete own account (body: `password`). 409 while a store is open or an order is in progress. Not for SUPER_ADMIN |
| POST   | `/api/auth/verify-email`      | Verify email with OTP            |
| POST   | `/api/auth/resend-otp`        | Resend email verification OTP    |

---

## Store

| Method | Endpoint                     | Description                                |
| ------ | ---------------------------- | ------------------------------------------ |
| POST   | `/api/v1/stores`             | Create store (OWNER)                       |
| GET    | `/api/v1/stores`             | List stores (Public/Role-filtered)         |
| GET    | `/api/v1/stores/{slug}`      | Store detail (Public)                      |
| PUT    | `/api/v1/stores/{id}`        | Update store (OWNER of store, SUPER_ADMIN), the slug does not change |
| DELETE | `/api/v1/stores/{id}`        | Delete store (OWNER of store, SUPER_ADMIN), only SUPER_ADMIN can delete a suspended store, 409 if it has orders or purchase orders |
| PATCH  | `/api/v1/stores/{id}/status` | Change status (OWNER, SUPER_ADMIN), only SUPER_ADMIN can suspend or unsuspend |

---

## Category

| Method | Endpoint                                     | Description                             |
| ------ | -------------------------------------------- | --------------------------------------- |
| POST   | `/api/v1/stores/{storeId}/categories`        | Create category (OWNER, ADMIN, MANAGER) |
| GET    | `/api/v1/stores/{storeId}/categories`        | List root categories with their subcategories, page and total count the roots (Public) |
| GET    | `/api/v1/stores/{storeId}/categories/{slug}` | Category detail by slug (Public)        |
| PUT    | `/api/v1/stores/{storeId}/categories/{id}`   | Update category (OWNER, ADMIN, MANAGER) |
| DELETE | `/api/v1/stores/{storeId}/categories/{id}`   | Delete category (OWNER, ADMIN, MANAGER) |

---

## Product

| Method | Endpoint                                         | Description                                              |
| ------ | ------------------------------------------------ | -------------------------------------------------------- |
| POST   | `/api/v1/stores/{storeId}/products`              | Create product (OWNER, ADMIN, MANAGER)                   |
| GET    | `/api/v1/stores/{storeId}/products`              | List product (Public, without DRAFT, 404 if the store is not ACTIVE, filter: name/category/sortByPrice) |
| GET    | `/api/v1/stores/{storeId}/products/internal`     | List products with detail (OWNER, ADMIN, MANAGER, STAFF) |
| GET    | `/api/v1/stores/{storeId}/products/internal/low-stock-count` | Number of products below their minimum stock (OWNER, ADMIN, MANAGER, STAFF) |
| GET    | `/api/v1/stores/{storeId}/products/{sku}`        | Product detail by SKU (Public, 404 for DRAFT or if the store is not ACTIVE) |
| GET    | `/api/v1/stores/{storeId}/products/{sku}/detail` | Product detail by SKU (INTERNAL: OWNER, ADMIN, MANAGER)  |
| PUT    | `/api/v1/stores/{storeId}/products/{id}`         | Update product (OWNER, ADMIN, MANAGER). Stock, min stock and status keep their value if not sent |
| DELETE | `/api/v1/stores/{storeId}/products/{id}`         | Delete product (OWNER, ADMIN, MANAGER), 409 if ordered   |

### Product Images

| Method | Endpoint                                                   | Description                                                                                    |
| ------ | ---------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| POST   | `/api/v1/stores/{storeId}/products/{id}/images/{filename}` | Upload product image, max 5 per product, JPEG/PNG/WEBP, max 5MB (OWNER, ADMIN, MANAGER, STAFF) |
| DELETE | `/api/v1/stores/{storeId}/products/{id}/images/{filename}` | Delete product image (OWNER, ADMIN, MANAGER, STAFF)                                            |

---

## Employee

| Method | Endpoint                                            | Description                            |
| ------ | --------------------------------------------------- | -------------------------------------- |
| POST   | `/api/v1/stores/{storeId}/employees`                | Create employee (OWNER, ADMIN). The email of a removed employee can be used again, any other existing email returns 409 |
| GET    | `/api/v1/stores/{storeId}/employees`                | List employees (OWNER, ADMIN, MANAGER) |
| PUT    | `/api/v1/stores/{storeId}/employees/{targetUserId}` | Update employee role (OWNER, ADMIN). Only OWNER can change an ADMIN |
| DELETE | `/api/v1/stores/{storeId}/employees/{targetUserId}` | Remove employee (OWNER, ADMIN). Only OWNER can remove an ADMIN |

---

## Explore (Public)

| Method | Endpoint           | Description                                                                                |
| ------ | ------------------ | ------------------------------------------------------------------------------------------ |
| GET    | `/api/v1/products` | List all products from active stores (Public, filter: name/storeId/categoryId/sortByPrice) |

---

## Orders

| Method | Endpoint                                      | Description                                      |
| ------ | --------------------------------------------- | ------------------------------------------------ |
| POST   | `/api/v1/orders`                              | Create order (CUSTOMER), optional `idempotencyKey` (UUID): a repeat returns the existing order. 400 if a quantity is above the stock |
| GET    | `/api/v1/orders`                              | List customer orders (CUSTOMER)                  |
| GET    | `/api/v1/orders/{id}`                         | Order detail (CUSTOMER)                          |
| DELETE | `/api/v1/orders/{id}`                         | Cancel order (CUSTOMER, from PENDING/PROCESSING) |
| GET    | `/api/v1/stores/{storeId}/orders`             | List store orders (OWNER, ADMIN, MANAGER, STAFF) |
| GET    | `/api/v1/stores/{storeId}/orders/{id}`        | Order detail (OWNER, ADMIN, MANAGER, STAFF)      |
| PATCH  | `/api/v1/stores/{storeId}/orders/{id}/status` | Update order status (OWNER, ADMIN, MANAGER)      |

---

## Suppliers

| Method | Endpoint                                  | Description                    |
| ------ | ----------------------------------------- | ------------------------------ |
| POST   | `/api/v1/stores/{storeId}/suppliers`      | Create supplier (OWNER, ADMIN) |
| GET    | `/api/v1/stores/{storeId}/suppliers`      | List suppliers (OWNER, ADMIN)  |
| GET    | `/api/v1/stores/{storeId}/suppliers/{id}` | Supplier detail (OWNER, ADMIN) |
| PUT    | `/api/v1/stores/{storeId}/suppliers/{id}` | Update supplier (OWNER, ADMIN) |
| DELETE | `/api/v1/stores/{storeId}/suppliers/{id}` | Delete supplier (OWNER, ADMIN), 409 if it has purchase orders |

---

## Purchase Orders

| Method | Endpoint                                               | Description                                                          |
| ------ | ------------------------------------------------------ | -------------------------------------------------------------------- |
| POST   | `/api/v1/stores/{storeId}/purchase-orders`             | Create PO (OWNER, ADMIN, MANAGER)                                    |
| GET    | `/api/v1/stores/{storeId}/purchase-orders`             | List POs (OWNER, ADMIN, MANAGER, STAFF)                              |
| GET    | `/api/v1/stores/{storeId}/purchase-orders/{id}`        | PO detail (OWNER, ADMIN, MANAGER, STAFF)                             |
| PATCH  | `/api/v1/stores/{storeId}/purchase-orders/{id}/status` | Update PO status (OWNER, ADMIN, MANAGER — stock added on `RECEIVED`) |

---

### More endpoints will be added as new features are implemented (e.g. analytics, reports, notifications).
