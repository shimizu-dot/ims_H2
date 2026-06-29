package com.example.IMS.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DbIdentityResetService implements CommandLineRunner {
    private static final List<String> ALL_ID_TABLES = List.of(
            "users",
            "suppliers",
            "categories",
            "unit_settings",
            "shelf_locations",
            "products",
            "product_suppliers",
            "inventory_balances",
            "stock_movements",
            "orders",
            "order_lines",
            "stocktakes",
            "stocktake_lines",
            "tags",
            "product_tags",
            "todos",
            "csv_jobs",
            "action_logs");

    private final JdbcTemplate jdbcTemplate;

    public DbIdentityResetService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        syncAllTableIdentitiesOnStartup();
    }

    public void resetForTargets(List<String> targets) {
        Set<String> tables = new LinkedHashSet<>();
        for (String target : targets) {
            tables.addAll(tablesByTarget(target));
        }
        for (String table : tables) {
            syncIdentityToMax(table);
        }
    }

    private void syncAllTableIdentitiesOnStartup() {
        for (String table : ALL_ID_TABLES) {
            syncIdentityToMax(table);
        }
    }

    private List<String> tablesByTarget(String target) {
        return switch (target) {
            case "users" -> List.of("users");
            case "suppliers" -> List.of("suppliers");
            case "categories" -> List.of("categories");
            case "units" -> List.of("unit_settings");
            case "shelves" -> List.of("shelf_locations");
            case "products" -> List.of("inventory_balances", "product_suppliers", "products");
            default -> new ArrayList<>();
        };
    }

    private long nextIdByMax(String table) {
        try {
            String query = "SELECT COALESCE(MAX(id), 0) FROM " + table;
            Long max = jdbcTemplate.queryForObject(Objects.requireNonNull(query, "query must not be null"), Long.class);
            long next = (max == null ? 0L : max) + 1L;
            return Math.max(next, 1L);
        } catch (Exception ignored) {
            return 1L;
        }
    }

    private void syncIdentityToMax(String table) {
        long nextId = nextIdByMax(table);
        try {
            String sql = "ALTER TABLE " + table + " ALTER COLUMN id RESTART WITH " + nextId;
            jdbcTemplate.execute(Objects.requireNonNull(sql, "sql must not be null"));
        } catch (Exception ignored) {
        }
    }
}
