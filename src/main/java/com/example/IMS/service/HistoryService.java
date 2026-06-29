package com.example.IMS.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.StockMovement;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.StockMovementRepository;

@Service
public class HistoryService {

    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;

    public HistoryService(ProductRepository productRepository,
                          StockMovementRepository stockMovementRepository,
                          InventoryBalanceRepository inventoryBalanceRepository) {
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
    }

    public List<ProductHistoryView> search(LocalDate fromDate, LocalDate toDate, String keyword) {
        if (fromDate == null || toDate == null) {
            return List.of();
        }
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("終了日は開始日以降を指定してください");
        }

        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.plusDays(1).atStartOfDay().minusNanos(1);
        String key = keyword == null ? "" : keyword.trim().toLowerCase();

        List<Product> targetProducts = productRepository.findAll().stream()
                .filter(p -> !p.isDeleted())
                .filter(p -> key.isEmpty()
                        || (p.getJanCode() != null && p.getJanCode().contains(key))
                        || (p.getProductName() != null && p.getProductName().toLowerCase().contains(key)))
                .sorted(Comparator.comparing(Product::getJanCode, Comparator.nullsLast(String::compareTo)))
                .toList();

        if (targetProducts.isEmpty()) {
            return List.of();
        }

        List<StockMovement> allMovements = stockMovementRepository.findByOccurredAtBetweenOrderByOccurredAtDescIdDesc(from, to);
        List<ProductHistoryView> views = new ArrayList<>();

        for (Product product : targetProducts) {
            List<MovementRow> rows = allMovements.stream()
                    .filter(m -> product.getId().equals(m.getProductId()))
                    .map(m -> new MovementRow(
                            m.getOccurredAt().toLocalDate(),
                            toDisplayType(m.getMovementType()),
                            m.getQty(),
                            m.getNote()))
                    .toList();
            if (rows.isEmpty()) {
                continue;
            }
            int currentQty = inventoryBalanceRepository.findByProductId(product.getId())
                    .map(InventoryBalance::getCurrentQty)
                    .orElse(0);
            views.add(new ProductHistoryView(
                    product.getId(),
                    product.getJanCode(),
                    product.getProductName(),
                    product.getSpec(),
                    product.getBaseStockQty(),
                    currentQty,
                    rows));
        }

        return views;
    }

    private String toDisplayType(String movementType) {
        if ("INBOUND".equals(movementType)) return "入庫";
        if ("OUTBOUND".equals(movementType)) return "出庫";
        return "調整";
    }

    public void undo(Long actionId) {}

    public record ProductHistoryView(Long productId,
                                     String janCode,
                                     String productName,
                                     String spec,
                                     Integer baseStockQty,
                                     Integer currentQty,
                                     List<MovementRow> movements) {}

    public record MovementRow(LocalDate date,
                              String movementType,
                              Integer quantity,
                              String note) {}
}

