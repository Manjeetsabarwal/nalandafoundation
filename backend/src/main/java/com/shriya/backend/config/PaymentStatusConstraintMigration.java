package com.shriya.backend.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(-99)
@RequiredArgsConstructor
public class PaymentStatusConstraintMigration implements CommandLineRunner {
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        // Existing deployments may have been created before free registration was added.
        // Hibernate updates columns, but it does not widen an existing CHECK constraint.
        jdbcTemplate.execute("ALTER TABLE student_registrations DROP CONSTRAINT IF EXISTS student_registrations_payment_status_check");
        jdbcTemplate.execute("ALTER TABLE student_registrations ADD CONSTRAINT student_registrations_payment_status_check "
                + "CHECK (payment_status IN ('CREATED', 'PAID', 'NOT_REQUIRED', 'FAILED'))");
    }
}
