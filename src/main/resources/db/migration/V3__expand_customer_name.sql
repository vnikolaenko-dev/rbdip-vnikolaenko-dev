ALTER TABLE customers ADD COLUMN first_name VARCHAR(255);
ALTER TABLE customers ADD COLUMN last_name VARCHAR(255);

UPDATE customers
SET first_name = split_part(trim(full_name), ' ', 1),
    last_name = NULLIF(ltrim(substring(trim(full_name) FROM length(split_part(trim(full_name), ' ', 1)) + 1)), '');

ALTER TABLE customers ALTER COLUMN first_name SET NOT NULL;

CREATE FUNCTION sync_customer_name()
RETURNS TRIGGER AS $body$
BEGIN
    IF (TG_OP = 'INSERT' AND NEW.full_name IS NOT NULL)
       OR (TG_OP = 'UPDATE' AND NEW.full_name IS DISTINCT FROM OLD.full_name) THEN
        NEW.first_name := split_part(trim(NEW.full_name), ' ', 1);
        NEW.last_name := NULLIF(ltrim(substring(trim(NEW.full_name) FROM length(NEW.first_name) + 1)), '');
    ELSE
        NEW.full_name := concat_ws(' ', NEW.first_name, NEW.last_name);
    END IF;
    RETURN NEW;
END;
$body$ LANGUAGE plpgsql;

CREATE TRIGGER sync_customer_name
BEFORE INSERT OR UPDATE ON customers
FOR EACH ROW EXECUTE FUNCTION sync_customer_name();

CREATE FUNCTION fill_order_customer_name()
RETURNS TRIGGER AS $body$
BEGIN
    SELECT full_name INTO NEW.customer_full_name FROM customers WHERE id = NEW.customer_id;
    RETURN NEW;
END;
$body$ LANGUAGE plpgsql;

CREATE TRIGGER fill_order_customer_name
BEFORE INSERT OR UPDATE OF customer_id ON orders
FOR EACH ROW EXECUTE FUNCTION fill_order_customer_name();

ALTER TABLE customers ADD CONSTRAINT uq_customers_name_contact
    UNIQUE NULLS NOT DISTINCT (first_name, last_name, address, phone);
