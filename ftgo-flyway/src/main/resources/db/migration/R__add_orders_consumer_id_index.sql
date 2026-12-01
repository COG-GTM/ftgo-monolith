-- GET /orders?consumerId= (OrderRepository.findAllByConsumerId) filters on consumer_id,
-- which had no index, so every call scanned the whole orders table.
-- Repeatable and idempotent so it applies after whichever V<n> migration lands first.
SET @ddl = (SELECT IF(COUNT(*) = 0,
                      'CREATE INDEX idx_orders_consumer_id ON orders (consumer_id)',
                      'DO 0')
            FROM information_schema.statistics
            WHERE table_schema = DATABASE()
              AND table_name = 'orders'
              AND index_name = 'idx_orders_consumer_id');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
