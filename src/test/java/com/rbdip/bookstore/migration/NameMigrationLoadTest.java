package com.rbdip.bookstore.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.BookstoreApplication;
import com.rbdip.bookstore.order.CreateOrderRequest;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.callback.BaseCallback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class NameMigrationLoadTest {

    private static final String NORMALIZED_VERSION = "2";
    private static final String EXPANDED_VERSION = "3";
    private static final int TEST_TIMEOUT_SECONDS = 90;
    private static final int WAIT_SECONDS = 15;
    private static final int WORKERS = 4;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final String ORDERS_PATH = "/orders";
    private static final String SEED_NAME = "Ivan Petrov";
    private static final String ADDRESS = "Moscow";
    private static final String LOAD_FIRST_NAME = "Load";
    private static final long PRODUCT_ID = 1L;

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    @Timeout(TEST_TIMEOUT_SECONDS)
    void apiKeepsReadingAndCreatingOrdersDuringContract() throws Exception {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        Flyway.configure().dataSource(dataSource).target(NORMALIZED_VERSION).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        seedDatabase(jdbc);

        try (var application = new SpringApplicationBuilder(BookstoreApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--spring.flyway.target=" + EXPANDED_VERSION,
                "--spring.jpa.properties.hibernate.generate_statistics=false",
                "--logging.level.root=WARN")) {
            assertBackfillAndDualWrite(jdbc);
            int port = ((ServletWebServerApplicationContext) application).getWebServer().getPort();
            var api = new TestRestTemplate(new RestTemplateBuilder()
                    .rootUri("http://localhost:" + port)
                    .setConnectTimeout(REQUEST_TIMEOUT).setReadTimeout(REQUEST_TIMEOUT));
            exerciseApiDuringMigration(dataSource, api, jdbc);
        }
    }

    private void seedDatabase(JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO customers (full_name, address) VALUES (?, ?)", SEED_NAME, ADDRESS);
        jdbc.update("""
                INSERT INTO orders (customer_id, customer_full_name)
                SELECT id, full_name FROM customers WHERE full_name = ?
                """, SEED_NAME);
        jdbc.update("INSERT INTO products (id, name, price) VALUES (?, ?, ?)", PRODUCT_ID, "Book", 10);
    }

    private void assertBackfillAndDualWrite(JdbcTemplate jdbc) {
        assertThat(jdbc.queryForObject("SELECT first_name FROM customers WHERE full_name = ?",
                String.class, SEED_NAME)).isEqualTo("Ivan");
        assertThat(jdbc.queryForObject("SELECT last_name FROM customers WHERE full_name = ?",
                String.class, SEED_NAME)).isEqualTo("Petrov");
        jdbc.update("INSERT INTO customers (full_name, address) VALUES (?, ?)", "Anna Sidorova", ADDRESS);
        assertThat(jdbc.queryForObject("SELECT first_name FROM customers WHERE full_name = ?",
                String.class, "Anna Sidorova")).isEqualTo("Anna");
        jdbc.update("INSERT INTO customers (first_name, last_name, address) VALUES (?, ?, ?)",
                "Petr", "Ivanov", ADDRESS);
        assertThat(jdbc.queryForObject("SELECT full_name FROM customers WHERE first_name = ?",
                String.class, "Petr")).isEqualTo("Petr Ivanov");
    }

    private void exerciseApiDuringMigration(PGSimpleDataSource dataSource, TestRestTemplate api, JdbcTemplate jdbc)
            throws Exception {
        var errors = new ConcurrentLinkedQueue<Throwable>();
        var running = new AtomicBoolean(true);
        var migrating = new AtomicBoolean(false);
        var sequence = new AtomicInteger();
        var ready = new CountDownLatch(WORKERS);
        var duringMigration = new CountDownLatch(WORKERS);
        var afterMigration = new CountDownLatch(WORKERS);
        var pool = Executors.newFixedThreadPool(WORKERS);
        try {
            for (int worker = 0; worker < WORKERS; worker++) {
                pool.submit(() -> {
                    while (running.get() && errors.isEmpty()) {
                        try {
                            readAndCreateOrder(api, sequence.incrementAndGet());
                            ready.countDown();
                            if (migrating.get()) {
                                duringMigration.countDown();
                            } else if (duringMigration.getCount() == 0) {
                                afterMigration.countDown();
                            }
                        } catch (Throwable error) {
                            errors.add(error);
                        }
                    }
                });
            }
            assertThat(ready.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("API before migration").isTrue();
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM customers
                    WHERE full_name IS DISTINCT FROM concat_ws(' ', first_name, last_name)
                    """, Integer.class)).isZero();
            migrating.set(true);
            Flyway.configure().dataSource(dataSource).callbacks(waitForRequests(duringMigration)).load().migrate();
            migrating.set(false);
            boolean apiResponded = afterMigration.await(WAIT_SECONDS, TimeUnit.SECONDS);
            assertThat(errors).as("API errors during migration").isEmpty();
            assertThat(apiResponded).as("API after migration").isTrue();
        } finally {
            running.set(false);
            pool.shutdown();
            if (!pool.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS)) {
                pool.shutdownNow();
            }
        }
        assertThat(errors).isEmpty();
        assertContract(jdbc);
    }

    private void assertContract(JdbcTemplate jdbc) {
        assertThat(jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name IN ('orders', 'customers')
                """, String.class)).doesNotContain("full_name", "customer_full_name");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM orders o JOIN customers c ON c.id = o.customer_id
                WHERE c.first_name = ?
                """, Integer.class, LOAD_FIRST_NAME)).isPositive();
    }

    private BaseCallback waitForRequests(CountDownLatch requests) {
        return new BaseCallback() {
            @Override
            public boolean supports(Event event, Context context) {
                return event == Event.BEFORE_EACH_MIGRATE;
            }

            @Override
            public void handle(Event event, Context context) {
                try {
                    assertThat(requests.await(WAIT_SECONDS, TimeUnit.SECONDS)).as("API during migration").isTrue();
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(error);
                }
            }
        };
    }

    private void readAndCreateOrder(TestRestTemplate api, int customerNumber) {
        var listing = api.getForEntity(ORDERS_PATH, String.class);
        assertThat(listing.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listing.getBody()).contains(SEED_NAME);

        var order = new CreateOrderRequest(LOAD_FIRST_NAME + " Customer" + customerNumber,
                ADDRESS, null, "regular", null, List.of(new CreateOrderRequest.Item(PRODUCT_ID, 1)));
        assertThat(api.postForEntity(ORDERS_PATH, order, String.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }
}
