DO $migration$
DECLARE
    retry_delay_seconds CONSTANT NUMERIC := 0.01;
    lock_deadline CONSTANT TIMESTAMPTZ := clock_timestamp() + INTERVAL '3 seconds';
BEGIN
    LOOP
        BEGIN
            LOCK TABLE customers, orders IN ACCESS EXCLUSIVE MODE NOWAIT;
            EXIT;
        EXCEPTION WHEN lock_not_available THEN
            IF clock_timestamp() >= lock_deadline THEN
                RAISE;
            END IF;
            PERFORM pg_sleep(retry_delay_seconds);
        END;
    END LOOP;
END;
$migration$;

DROP TRIGGER fill_order_customer_name ON orders;
DROP FUNCTION fill_order_customer_name();
DROP TRIGGER sync_customer_name ON customers;
DROP FUNCTION sync_customer_name();

ALTER TABLE customers DROP CONSTRAINT uq_customers_contact;
ALTER TABLE customers DROP COLUMN full_name;
ALTER TABLE orders DROP COLUMN customer_full_name;
