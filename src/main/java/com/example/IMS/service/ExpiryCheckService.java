package com.example.IMS.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.IMS.entity.ExpiryCheck;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.StockMovement;
import com.example.IMS.repository.ExpiryCheckRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.StockMovementRepository;

@Service
public class ExpiryCheckService {

    private final ExpiryCheckRepository expiryCheckRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final JdbcTemplate jdbcTemplate;

    public ExpiryCheckService(ExpiryCheckRepository expiryCheckRepository,
                              ProductRepository productRepository,
                              StockMovementRepository stockMovementRepository,
                              JdbcTemplate jdbcTemplate) {
        this.expiryCheckRepository = expiryCheckRepository;
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void registerExpiry(Long productId, LocalDate expiryDate, Integer inboundQty) {
        ensureTable();
        if (productId == null || expiryDate == null || inboundQty == null || inboundQty <= 0) {
            return;
        }
        ExpiryCheck check = new ExpiryCheck();
        check.setProductId(productId);
        check.setExpiryDate(expiryDate);
        check.setInboundQty(inboundQty);
        check.setChecked(false);
        expiryCheckRepository.save(check);
    }

    public List<ExpiryCheckRow> listUncheckedRows(LocalDate fromDate, LocalDate toDate, String keyword) {
        ensureTable();
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("終了日は開始日以降を指定してください");
        }
        boolean includeChecked = fromDate != null || toDate != null;
        List<ExpiryCheck> checks = includeChecked
                ? expiryCheckRepository.findAllByOrderByExpiryDateAscIdAsc()
                : expiryCheckRepository.findByCheckedFalseOrderByExpiryDateAscIdAsc();
        if (checks.isEmpty()) {
            return List.of();
        }
        String key = keyword == null ? "" : keyword.trim().toLowerCase();

        List<Long> productIds = checks.stream().map(ExpiryCheck::getProductId).distinct().toList();
        Map<Long, Product> products = productRepository.findAllById(
                        Objects.requireNonNull(productIds, "productIds must not be null"))
                .stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        return checks.stream()
                .map(c -> {
                    if (fromDate != null && c.getExpiryDate().isBefore(fromDate)) {
                        return null;
                    }
                    if (toDate != null && c.getExpiryDate().isAfter(toDate)) {
                        return null;
                    }
                    Product p = products.get(c.getProductId());
                    if (p == null || p.isDeleted()) {
                        return null;
                    }
                    if (!key.isEmpty()) {
                        boolean janMatch = p.getJanCode() != null && p.getJanCode().contains(key);
                        boolean nameMatch = p.getProductName() != null && p.getProductName().toLowerCase().contains(key);
                        if (!janMatch && !nameMatch) {
                            return null;
                        }
                    }
                    int inboundQty = c.getInboundQty() == null ? 0 : c.getInboundQty();
                    if (inboundQty <= 0) {
                        inboundQty = resolveInboundQty(c.getProductId(), c.getExpiryDate());
                    }
                    return new ExpiryCheckRow(
                            c.getId(),
                            c.getExpiryDate(),
                            p.getJanCode(),
                            p.getProductName(),
                            inboundQty,
                            c.isChecked() ? "済" : "未");
                })
                .filter(r -> r != null)
                .toList();
    }

    @Transactional
    public void markChecked(Long id) {
        ensureTable();
        ExpiryCheck check = expiryCheckRepository.findById(Objects.requireNonNull(id, "id must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("期限チェック対象が見つかりません"));
        check.setChecked(true);
        expiryCheckRepository.save(check);
    }

    private void ensureTable() {
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS expiry_checks (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                product_id BIGINT NOT NULL,
                expiry_date DATE NOT NULL,
                checked BOOLEAN NOT NULL,
                inbound_qty INTEGER NOT NULL DEFAULT 0,
                created_at TIMESTAMP,
                updated_at TIMESTAMP
            )
            """);
        jdbcTemplate.execute("ALTER TABLE expiry_checks ADD COLUMN IF NOT EXISTS inbound_qty INTEGER NOT NULL DEFAULT 0");
    }

    private int resolveInboundQty(Long productId, LocalDate expiryDate) {
        if (productId == null || expiryDate == null) {
            return 0;
        }
        String token = "賞味期限: " + String.format("%04d/%02d/%02d", expiryDate.getYear(), expiryDate.getMonthValue(), expiryDate.getDayOfMonth());
        List<StockMovement> movements = stockMovementRepository.findByProductIdAndMovementTypeOrderByOccurredAtDescIdDesc(productId, "INBOUND");
        for (StockMovement m : movements) {
            if (m.isUndone()) {
                continue;
            }
            String note = m.getNote() == null ? "" : m.getNote();
            if (note.contains(token)) {
                return Math.max(m.getQty(), 0);
            }
        }
        return 0;
    }

    public record ExpiryCheckRow(Long id,
                                 LocalDate expiryDate,
                                 String janCode,
                                 String productName,
                                 Integer inboundQty,
                                 String status) {}
}
