# Ecommerce Order Management System

A multi-seller e-commerce order management REST API built with Spring Boot,
featuring JWT authentication, role-based access control, real business-rule
validation (stock checks + an order status state machine), and a live public
deployment.

**Live API:** https://ecommerce-order-management-production.up.railway.app
**Interactive API docs (Swagger):** https://ecommerce-order-management-production.up.railway.app/swagger-ui/index.html

> This is an API-only backend project — there is currently no web frontend.
> It's designed to be explored via the Swagger UI link above or a tool like
> Postman (see the exported collection in this repo).

---

## Tech Stack

- **Java 17**, **Spring Boot 4.1**
- **Spring Web**, **Spring Data JPA**, **Spring Security**
- **JWT** (jjwt) for stateless authentication
- **MySQL** (managed instance on Railway)
- **Lombok**, **Bean Validation**
- **JUnit 5 + Mockito + AssertJ** for testing
- **springdoc-openapi** for Swagger/OpenAPI docs
- **Docker** (multi-stage build) deployed on **Railway**

## Features

- **Domain modeling** — 6 JPA entities (`User`, `Seller`, `Category`,
  `Product`, `Order`, `OrderItem`) with proper 1:1, 1:M, and M:1 relationships.
- **Product & Category CRUD** — full REST endpoints with pagination and
  sorting on product listing.
- **Order placement with real business logic** — validates stock
  availability, deducts inventory transactionally, and snapshots each
  product's price at the moment of purchase.
- **Order status state machine** — `PLACED → CONFIRMED → SHIPPED →
  DELIVERED`, with `CANCELLED` reachable from the earlier states. Illegal
  transitions (e.g. skipping straight to `DELIVERED`) are rejected.
- **JWT authentication** — signup/login with BCrypt-hashed passwords.
  Signing up as a `SELLER` automatically creates a linked seller profile.
- **Role-based authorization** — `ADMIN` / `SELLER` / `CUSTOMER` roles
  enforced per-endpoint (e.g. only sellers/admins can create products).
- **Centralized exception handling** — a `@RestControllerAdvice` converts
  every thrown exception into a consistent JSON error shape with the
  correct HTTP status, instead of raw stack traces.
- **Automated tests** — unit tests covering order placement, stock
  validation, and status transitions, plus a `MockMvc` controller test.
- **Interactive API docs** — auto-generated Swagger/OpenAPI UI.
- **Containerized & deployed** — multi-stage Dockerfile, live on Railway
  with a managed MySQL database, auto-deploying on every push to `main`.

## Architecture

### Deployment

![Deployment architecture](docs/diagrams/01_deployment_architecture.png)

A push to `main` on GitHub triggers Railway to rebuild the Docker image and
redeploy automatically, alongside a managed MySQL instance.

### Request flow

![Request flow through the layers](docs/diagrams/02_request_flow.png)

Every request passes through a JWT filter, then a thin controller, a service
(where business logic lives), and a repository. DTOs (not entities) are what
controllers actually expose to clients, which avoids circular JSON
serialization and keeps the API contract independent of the database schema.

### Data model

![Entity relationship diagram](docs/diagrams/03_erd.png)

### Order status state machine

![Order status state machine](docs/diagrams/04_order_state_machine.png)

Transitions are governed by a transition-map pattern on the `OrderStatus`
enum itself, rather than nested if/else logic in the service layer.

## API Overview

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login` |
| Categories | `GET /api/categories`, `GET /api/categories/{id}`, `POST /api/categories`, `PUT /api/categories/{id}`, `DELETE /api/categories/{id}` |
| Products | `GET /api/products` (paginated + sortable), `GET /api/products/{id}`, `POST /api/products`, `PUT /api/products/{id}`, `DELETE /api/products/{id}` |
| Orders | `POST /api/orders`, `GET /api/orders`, `GET /api/orders/{id}`, `PATCH /api/orders/{id}/status` |

Full request/response schemas are available in the live Swagger UI linked
above, or in `postman/Ecommerce-Order-Management.postman_collection.json`
in this repo.

## Running Locally

1. Clone the repo and open it in your IDE of choice (built with Eclipse STS).
2. Create a local MySQL database, e.g. `ecommerce_db`.
3. Set the following environment variables (or edit the defaults in
   `src/main/resources/application.properties`):

   ```
   DB_URL=jdbc:mysql://localhost:3306/ecommerce_db
   DB_USER=root
   DB_PASS=your_password
   JWT_SECRET=a-long-random-string
   JWT_EXPIRATION_MS=86400000
   ```

4. Run the app (`./mvnw spring-boot:run` or run the main class from your IDE).
5. Visit `http://localhost:8080/swagger-ui/index.html` to explore the API.

## Running Tests

```
./mvnw test
```

## Project Structure

```
com.example.ecommerce
├── entity        8 files  — JPA entities + Role/OrderStatus enums
├── repository     5 files  — Spring Data JPA repositories
├── dto           13 files  — request/response objects, decoupled from entities
├── service        4 files  — business logic
├── controller     4 files  — REST endpoints
├── security       4 files  — JWT generation/validation, UserDetailsService
├── config         1 file   — Spring Security configuration
└── exception      5 files  — custom exceptions + global handler
```

## Known Limitations / Roadmap

- `GET /api/orders/{id}` currently allows any authenticated user to view any
  order by id — restricting customers to their own orders is a planned
  improvement (needs an ownership check in `OrderService`, not just a
  security rule).
- Order placement currently accepts a client-supplied `userId` rather than
  deriving it from the authenticated JWT — a deliberate temporary choice
  made before auth existed (Day 3, before Day 4), flagged to fix.
- No frontend yet — this is an API-only project. A lightweight demo UI is a
  planned next step.
- Test coverage currently covers order logic and one controller; broader
  coverage (ProductService, AuthService, security filter) is a future
  improvement.

## License

This project is available for portfolio and educational purposes.
