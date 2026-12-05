-- 1. Creazione del database
CREATE DATABASE IF NOT EXISTS marf_shop
CHARACTER SET utf8mb4 
COLLATE utf8mb4_unicode_ci;

-- 2. Selezione del database
USE marf_shop;

-- 3. Tabella user (Supporto login Locale e Google OAuth2)
CREATE TABLE user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NULL, -- Nullabile per chi accede tramite Google
    provider VARCHAR(50) NOT NULL DEFAULT 'LOCAL', -- 'LOCAL' o 'GOOGLE'
    google_id VARCHAR(255) NULL UNIQUE, -- ID univoco di Google
    role VARCHAR(50) NOT NULL DEFAULT 'ROLE_USER', -- ROLE_USER o ROLE_ADMIN
    email_verified BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3a. Token monouso per verifica email e recupero password
CREATE TABLE account_action_token (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    consumed_at TIMESTAMP NULL,
    CONSTRAINT fk_account_action_token_user
        FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    INDEX idx_account_action_token_user_purpose_created (user_id, purpose, created_at)
);

-- 4. Tabella product (Catalogo modelli di borse)
CREATE TABLE product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    variant VARCHAR(255) NULL,
    description TEXT NULL,
    price DECIMAL(10, 2) NOT NULL,
    category VARCHAR(100) NOT NULL,
    image_path VARCHAR(500) NULL,
    is_customizable BOOLEAN DEFAULT TRUE
);

-- 5. Tabella stock (Gestione delle singole unità fisiche o slot in magazzino)
CREATE TABLE stock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    order_item_id BIGINT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'available', -- 'available', 'commissioned', 'sold', 'removed'
    date_added TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE
);

-- 6. Tabella order (Ordini effettuati - protetta da backtick perché parola riservata)
CREATE TABLE `order` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    delivery_type VARCHAR(50) NOT NULL,
    total DECIMAL(10, 2) NOT NULL, -- Totale bloccato al momento dell'acquisto
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE
);

-- 7. Tabella order_item (Dettaglio prodotti associati all'ordine)
CREATE TABLE order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    unit_price DECIMAL(10, 2) NOT NULL, -- Prezzo congelato al momento dell'acquisto
    FOREIGN KEY (order_id) REFERENCES `order`(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE
);

ALTER TABLE stock
    ADD CONSTRAINT fk_stock_order_item
    FOREIGN KEY (order_item_id) REFERENCES order_item(id) ON DELETE SET NULL;

-- Riga singleton usata per serializzare le prenotazioni della coda commissioni.
CREATE TABLE commission_queue_lock (
    id BIGINT PRIMARY KEY
);
INSERT INTO commission_queue_lock (id) VALUES (1);

-- 8. Tabella wishlist (Preferiti degli utenti)
CREATE TABLE wishlist (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    date_added TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE,
    CONSTRAINT unique_user_product_wishlist UNIQUE (user_id, product_id)
);

-- 9. Tabella basket (Carrello della spesa)
CREATE TABLE basket (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE,
    CONSTRAINT unique_user_product_basket UNIQUE (user_id, product_id)
);

-- 10. Tabella notification_request ("Notifica quando disponibile")
CREATE TABLE notification_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    notified BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE
);