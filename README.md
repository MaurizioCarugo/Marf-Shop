# Marf - Artisanal E-Commerce & Commission Queue System

An artisanal e-commerce web application built for **Marf**, developed using Java 21 and Spring Boot 4.2. It is designed to showcase handmade crochet bags, manage stock-based and custom-made commission orders with a production queue limit, handle back-in-stock notifications, and provide a secure administrative dashboard.

## 🛠️ Tech Stack

- **Backend:** Java 21, Spring Boot 4.2, Spring Data JPA / Hibernate, Spring Security (with OAuth2 Client), Bean Validation, Lombok
- **Frontend:** Thymeleaf, HTML5, CSS3, JavaScript
- **Database:** MySQL 8.0
- **Containerization:** Docker & Docker Compose

## ✨ Core Features

- **Product Catalog:** Browse handmade crochet bags (replicable items with real-time stock management).
- **Custom Commissions:** Order custom-made pieces with an automatic queue limit to prevent workload overflow.
- **Back-in-Stock Notifications:** "Notify me when available" feature for out-of-stock items and newly opened commission slots.
- **Admin Dashboard:** Secure management area for updating product catalogs, tracking orders, and managing production statuses.

## 🗄️ Database Architecture

The application uses **MySQL 8.0** with a relational model tailored to artisanal production workflows:

- **`user`**: Manages registered users, supporting both local authentication and Google OAuth2 login with role-based permissions (`ROLE_USER`, `ROLE_ADMIN`).
- **`product`**: Stores the catalog blueprints for handbag models (name, variant, description, base price, and customizability flag).
- **`stock`**: Tracks individual physical inventory units or production slots with explicit status states (`available`, `commissioned`, `sold`, `removed`).
- **`order` & `order_item`**: Manages customer checkouts and order items, freezing product unit prices and order totals at the moment of purchase.
- **`wishlist` & `basket`**: Manages user-specific favorite items and shopping cart contents.
- **`notification_request`**: Powers the "Notify when available" feature for out-of-stock products or newly available commission slots.

## 🚧 Project Status

Foundational project setup is in place: Maven build, MySQL 8.0 Docker container (`mysql_marf_db` on port `3307`), and initial domain entities (`Product`, `Stock`) are working. Remaining domain models, repositories, services, controllers, and Thymeleaf views are being implemented incrementally.

## 🚀 Getting Started

### Prerequisites

- Git
- Java 21
- Docker & Docker Compose

### Local Development Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/tuo-username/marf-shop.git
   cd marf-shop
Start the MySQL database container:

Bash
docker compose up -d
Run the Spring Boot application:

Bash
./mvnw spring-boot:run
(On Windows PowerShell, use .\mvnw.cmd spring-boot:run.)

Open your browser and access the application at: http://localhost:8080

### Authentication

The application supports both local accounts and Google OpenID Connect. Local accounts authenticate with their email and a BCrypt password hash in the `user` table; provision them with `provider=LOCAL` and a supported role (`ROLE_USER` or `ROLE_ADMIN`). Plaintext and other non-BCrypt password values are disabled and must be reset. This project does not expose local account registration or password-reset flows.

To enable Google sign-in, create an OAuth 2.0 **Web application** client in Google Cloud and set these environment variables before starting the application:

- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_ID`
- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENT_SECRET`
- `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_SCOPE` to `openid,email,profile`

For local development, add `http://localhost:8080/login/oauth2/code/google` as an authorized redirect URI in Google Cloud. Spring Security exposes the sign-in entry point at `/oauth2/authorization/google`; when the client registration is configured, its generated `/login` page shows the Google option. Do not commit the client secret to the repository.

Google accounts must return a verified email. On first sign-in, a verified email matching an existing account links that account while preserving its role; otherwise a new `ROLE_USER` account is created. Existing `ROLE_ADMIN` assignments are preserved when linking, but new Google accounts are never admins. Assign admin roles only through a trusted operator process.