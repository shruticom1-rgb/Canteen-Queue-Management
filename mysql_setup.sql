CREATE DATABASE IF NOT EXISTS canteen_queue;
USE canteen_queue;

CREATE TABLE IF NOT EXISTS users (
    email VARCHAR(255) NOT NULL PRIMARY KEY,
    user_id INT NOT NULL AUTO_INCREMENT UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS queue_ticket (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ticket_number INT NOT NULL UNIQUE,
    user_email VARCHAR(255) NULL,
    status ENUM('waiting', 'serving', 'completed', 'cancelled') DEFAULT 'waiting',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    served_at TIMESTAMP NULL,
    CONSTRAINT fk_queue_ticket_user
        FOREIGN KEY (user_email) REFERENCES users(email)
        ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS payments (
    payment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_email VARCHAR(255) NOT NULL,
    queue_token INT NOT NULL,
    payment_method ENUM('Cash', 'UPI', 'Card') NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    payment_status ENUM('simulated_paid') NOT NULL DEFAULT 'simulated_paid',
    is_simulated BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_payments_user_token (user_email, queue_token),
    CONSTRAINT fk_payments_user_email
        FOREIGN KEY (user_email) REFERENCES users(email)
        ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS menu_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    category VARCHAR(100) NOT NULL,
    description TEXT,
    available BOOLEAN DEFAULT TRUE,
    image_url VARCHAR(255) NULL
);

CREATE TABLE IF NOT EXISTS orders (
    order_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    order_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    total_amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'pending',
    CONSTRAINT fk_orders_user_id
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS order_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    menu_item_id INT NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    price DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_order_items_menu
        FOREIGN KEY (menu_item_id) REFERENCES menu_items(id)
);

-- Create a dedicated application user separately with a unique local password.
-- Required application privileges: SELECT, INSERT, UPDATE, DELETE on canteen_queue.*.

INSERT INTO users (email, password_hash, full_name)
VALUES
('demo@canteen.com', 'canteen123', 'Demo User')
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    full_name = VALUES(full_name);

INSERT INTO menu_items (name, price, category, description, available)
VALUES
('Veg Burger', 80.00, 'Main Course', 'Fresh vegetable burger', TRUE),
('Cheese Pizza', 120.00, 'Fast Food', 'Loaded cheese pizza', TRUE),
('Veg Sandwich', 60.00, 'Snack', 'Healthy veg sandwich', TRUE),
('Pasta', 100.00, 'Main Course', 'Creamy pasta', TRUE),
('Cold Coffee', 50.00, 'Beverage', 'Chilled coffee', TRUE)
ON DUPLICATE KEY UPDATE
    price = VALUES(price),
    category = VALUES(category),
    description = VALUES(description),
    available = VALUES(available);
