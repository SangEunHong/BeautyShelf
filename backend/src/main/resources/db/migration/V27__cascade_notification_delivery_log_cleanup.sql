ALTER TABLE notification_delivery_logs DROP FOREIGN KEY fk_delivery_user;
ALTER TABLE notification_delivery_logs DROP FOREIGN KEY fk_delivery_product;
ALTER TABLE notification_delivery_logs DROP FOREIGN KEY fk_delivery_product_unit;
ALTER TABLE notification_delivery_logs
    ADD CONSTRAINT fk_delivery_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_delivery_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_delivery_product_unit FOREIGN KEY (product_unit_id) REFERENCES product_units(id) ON DELETE CASCADE;
