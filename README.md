# Marf Shop

Marf Shop is an e-commerce and commission-management application for handmade crochet bags. It combines a product catalog, stock management, shopping basket, wishlist, order lifecycle, back-in-stock notifications and a production commission queue.

The application is implemented with Java 21 and Spring Boot 4.2.

## Technology

- Java 21
- Spring Boot 4.2
- Spring MVC
- Spring Data JPA / Hibernate
- Spring Security and Spring Security OAuth2 Client
- Thymeleaf dependency
- MySQL 8.0
- Maven Wrapper
- Docker and Docker Compose
- Lombok

## Project status

Backend domain logic, repositories, services, security and controller tests are
implemented, along with the Thymeleaf storefront, account, order and
administration views under `src/main/resources/templates`. The custom login
page supports local authentication and appears as the entry point for Google
sign-in when that provider is configured. View rendering is covered by focused
MVC tests.

## Features

### Catalog and commerce

- Browse products and view individual product details.
- View real-time available stock for each product.
- Add products to a user-specific basket.
- Update quantities or remove basket items.
- Place a standard order from the basket.
- Maintain a user-specific wishlist.

### Commissions

- Request custom commissions for customizable products.
- Create commission stock linked to the submitted order item.
- Limit the active commission queue to five slots.
- Block commission requests when the queue is full.

### Orders

- View order history and order details.
- Freeze the product unit price and order total at checkout.
- Manage order status from the administration area:
  `PENDING`, `IN_PROGRESS`, `COMPLETED` or `CANCELLED`.
- Release or remove stock according to the order lifecycle.

### Notifications

- Allow authenticated users to subscribe to back-in-stock notifications.
- Store notification requests per user and product.
- Email subscribers after stock becomes available; retry failed delivery up to
  the configured maximum number of attempts.

### Administration

The `/admin` area requires the `ROLE_ADMIN` role and supports:

- Product creation and updates.
- Product deletion.
- Stock creation.
- Marking stock as `sold` or `removed`.
- Viewing available and commissioned stock.
- Viewing all orders.
- Updating order statuses.
- Downloading order, sales and current-stock CSV reports.

### Administrative CSV reports

The following downloads require `ROLE_ADMIN` and do not depend on an HTML page:

| Download | Contents |
| --- | --- |
| `GET /admin/reports/orders.csv` | One row per order: customer, date, status, delivery type, total and line count. |
| `GET /admin/reports/sales.csv` | Units and gross amount grouped by product, from `COMPLETED` orders only. |
| `GET /admin/reports/stock.csv` | Current stock units, including status, date added and linked order when present. |

Orders and sales accept optional ISO date parameters, for example
`/admin/reports/orders.csv?from=2026-01-01&to=2026-01-31`. Both dates are
inclusive and filter by order date; a `from` date later than `to` is rejected.
The sales report uses the frozen `OrderItem.unitPrice` and is not a record of
payments received. The stock report is a current snapshot; stock history is not
stored by the application.

CSV downloads use a semicolon separator and UTF-8 with BOM for compatibility
with Excel in Italian locales. Cells containing delimiters, quotes or line
breaks are escaped.

## Application routes

| Area | Route | Access |
| --- | --- | --- |
| Catalog | `/catalog` | Public |
| Product detail | `/catalog/{productId}` | Public |
| Basket | `/basket` | Authenticated |
| Wishlist | `/wishlist` | Authenticated |
| Orders | `/orders` | Authenticated |
| Commission form | `/commissions/new?productId={productId}` | Authenticated |
| Administration | `/admin` | `ROLE_ADMIN` |
| Administrative CSV reports | `/admin/reports/{orders,sales,stock}.csv` | `ROLE_ADMIN` |
| Local login | `/login` | Public |
| Local registration | `POST /api/auth/register` | Public, CSRF protected |
| Email verification | `POST /api/auth/verify-email` | Public, CSRF protected |
| Password reset request | `POST /api/auth/password-reset/request` | Public, CSRF protected |
| Password reset completion | `POST /api/auth/password-reset/confirm` | Public, CSRF protected |

Spring Security also exposes the Google login entry point as
`/oauth2/authorization/google` when OAuth2 is configured.

## Database model

The MySQL database is managed by JPA with `spring.jpa.hibernate.ddl-auto=update`.

Main entities:

- `User`: local or Google accounts, verified email state, BCrypt password, provider and role.
- `Product`: catalog model, variant, description, price, category and image.
- `Stock`: physical inventory or commission slot with status `available`,
  `commissioned`, `sold` or `removed`.
- `Order` and `OrderItem`: checkout and its line items.
- `Basket`: user basket and quantities.
- `Wishlist`: unique user/product favorites.
- `NotificationRequest`: user subscriptions for product availability.
- `AccountActionToken`: hashed, expiring email-verification and password-reset tokens.
- `CommissionQueueLock`: database row used to serialize commission queue operations.

`CREAZIONE DATABASE.sql` contains a reference SQL schema. It creates the database
named `marf`, while the application configuration uses `marf_shop` by default.
Use only the database name that matches `spring.datasource.url`.

## Prerequisites

- Git
- Java 21
- Docker and Docker Compose

## Getting started

### 1. Start MySQL

From the repository root:

```powershell
docker compose up -d
docker compose ps
```

This starts `mysql_marf_db` with:

- Host port: `3307`
- Database: `marf_shop`
- Application user: `shop_user`
- Application password: `shop_password`
- Persistent Docker volume: `mysql_data`

For a fresh MySQL volume, JPA creates or updates the application tables when the
Spring application starts.

### 2. Run the application

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS or Git Bash:

```bash
./mvnw spring-boot:run
```

Open <http://localhost:8080>.

The default local MySQL URL is:

```text
jdbc:mysql://localhost:3307/marf_shop
```

### 3. Build and test

Run all tests:

```powershell
.\mvnw.cmd test
```

Create the executable JAR:

```powershell
.\mvnw.cmd clean package
```

The JAR is written to `target/`.

## Docker

The Docker image builds the application with Maven and runs it on Java 21:

```powershell
docker build -t marf-shop .
docker run --rm -p 8080:8080 marf-shop
```

The application container must be able to reach MySQL. Because `localhost` inside
the application container refers to that container, running the JAR container
with the default datasource settings requires a networked datasource override
that targets the MySQL service or host address.

For local development, `docker compose up -d` currently provides MySQL only;
Spring Boot is run with Maven on the host.

## Authentication

The application supports local authentication and Google OpenID Connect.

### Local accounts

- Passwords are stored with BCrypt.
- New local accounts can register using the API below and must verify their
  email address before local sign-in is enabled.
- Registrations always receive `ROLE_USER`; the public API cannot create
  administrator accounts.
- A local account must use `provider=LOCAL` and a role of `ROLE_USER` or
  `ROLE_ADMIN`.
- Plaintext or unsupported password values cannot be used for authentication.
- Passwords must contain at least 12 characters and no more than 72 UTF-8 bytes.
- Existing accounts remain verified when the `email_verified` column is added.

The role `ROLE_ADMIN` is required for all routes below `/admin`.

### Registration and password reset API

These are JSON endpoints; no HTML pages are included. POST requests remain
protected by Spring Security CSRF, so browser clients must send a valid CSRF
token.

Register with `POST /api/auth/register`:

```json
{"name":"Person","email":"person@example.test","password":"a long password"}
```

The API responds with HTTP 202 and a generic message. If the address is new, it
sends a verification token by email. Submit it to `POST /api/auth/verify-email`:

```json
{"token":"token-from-email"}
```

Request a password reset with `POST /api/auth/password-reset/request`:

```json
{"email":"person@example.test"}
```

The response is the same whether or not a verified local account exists. A
reset token is emailed only for verified `LOCAL` accounts; Google accounts
continue to use Google Sign-In. Complete the reset with
`POST /api/auth/password-reset/confirm`:

```json
{"token":"token-from-email","newPassword":"a different long password"}
```

Tokens are random, single-use, and stored only as hashes. Verification tokens
expire after 24 hours; reset tokens expire after 30 minutes. Email sends to the
same account and purpose are throttled for 60 seconds. Override these defaults
with `AUTH_VERIFICATION_TOKEN_TTL_HOURS`,
`AUTH_PASSWORD_RESET_TOKEN_TTL_MINUTES`, and
`AUTH_EMAIL_COOLDOWN_SECONDS`. SMTP uses the settings documented under
[Restock notification email](#restock-notification-email).

### Google OpenID Connect

Create an OAuth 2.0 **Web application** client in Google Cloud, then set:

```text
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_SCOPE
```

Set the scope to `openid,email,profile`.

PowerShell example:

```powershell
$env:SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID="your-client-id"
$env:SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET="your-client-secret"
$env:SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_SCOPE="openid,email,profile"
.\mvnw.cmd spring-boot:run
```

For local development, add this authorized redirect URI in Google Cloud:

```text
http://localhost:8080/login/oauth2/code/google
```

Google sign-in behavior:

- A Google account must return a verified email.
- A verified email matching an existing account links to that account.
- Existing roles are preserved during linking.
- A new Google account receives `ROLE_USER`.
- New Google accounts are never automatically promoted to `ROLE_ADMIN`.
- Never commit OAuth2 credentials to the repository.

## Configuration

The default database settings are in `src/main/resources/application.properties`.

They can be overridden with standard Spring environment variables, for example:

```text
SPRING_DATASOURCE_URL
SPRING_DATASOURCE_USERNAME
SPRING_DATASOURCE_PASSWORD
SPRING_JPA_HIBERNATE_DDL_AUTO
```

The repository currently contains development credentials for local use. They
should be replaced or overridden for deployed environments.

### Restock notification email

Configure SMTP with environment variables before expecting restock emails to be
delivered:

```text
SMTP_HOST
SMTP_PORT
SMTP_USERNAME
SMTP_PASSWORD
SMTP_FROM
SMTP_AUTH
SMTP_STARTTLS_ENABLE
```

By default, the application attempts to use `localhost:25`. Failed sends are
retried every 60 seconds, up to five attempts. Override these defaults with
`NOTIFICATION_RETRY_INTERVAL_MS` and `NOTIFICATION_MAX_ATTEMPTS`. A request is
marked as notified only after the email sender accepts it; SMTP cannot guarantee
exactly-once delivery if the database update fails after a successful send.

## Project structure

```text
src/main/java/it/maurizioc/marf
├── config        Spring Security configuration
├── controller    Web routes and request handling
├── model         JPA entities and order status
├── repository    Spring Data JPA repositories
└── service       Commerce, stock and authentication business logic

src/main/resources
├── application.properties
├── static
│   ├── css
│   ├── img
│   └── js
└── templates
    ├── admin
    ├── basket
    ├── catalog
    ├── commissions
    ├── fragments
    ├── orders
    ├── login.html
    └── wishlist

src/test/java/it/maurizioc/marf
├── controller    Controller and security tests
└── service       Service, lifecycle and authentication tests
```