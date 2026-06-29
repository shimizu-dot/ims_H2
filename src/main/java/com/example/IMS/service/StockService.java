package com.example.IMS.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.StockMovement;
import com.example.IMS.entity.Supplier;
import com.example.IMS.form.StockInboundForm;
import com.example.IMS.form.StockOutboundForm;
import com.example.IMS.form.StockTransactionForm;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.ProductSupplierRepository;
import com.example.IMS.repository.StockMovementRepository;
import com.example.IMS.repository.SupplierRepository;

@Service
public class StockService {

    private final InventoryBalanceRepository inventoryBalanceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;
    private final ProductSupplierRepository productSupplierRepository;
    private final SupplierRepository supplierRepository;
    private final ExpiryCheckService expiryCheckService;

    public StockService(
            InventoryBalanceRepository inventoryBalanceRepository,
            StockMovementRepository stockMovementRepository,
            ProductRepository productRepository,
            ProductSupplierRepository productSupplierRepository,
            SupplierRepository supplierRepository,
            ExpiryCheckService expiryCheckService) {
        this.inventoryBalanceRepository = inventoryBalanceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.productRepository = productRepository;
        this.productSupplierRepository = productSupplierRepository;
        this.supplierRepository = supplierRepository;
        this.expiryCheckService = expiryCheckService;
    }

    @Transactional
    public void registerInbound(StockInboundForm form) {
        InventoryBalance balance = inventoryBalanceRepository.findByProductId(form.getProductId())
                .orElseGet(() -> createBalance(form.getProductId()));

        int nextQty = balance.getCurrentQty() + form.getQuantity();
        balance.setCurrentQty(nextQty);
        balance.setLastMovementAt(LocalDateTime.now());
        inventoryBalanceRepository.save(balance);

        StockMovement movement = new StockMovement();
        movement.setMovementType("INBOUND");
        movement.setProductId(form.getProductId());
        movement.setQty(form.getQuantity());
        movement.setOccurredAt(form.getOccurredAt().atStartOfDay());
        movement.setNote(form.getNote());
        movement.setUndone(false);
        stockMovementRepository.save(movement);
    }

    @Transactional
    public void registerOutbound(StockOutboundForm form) {
        InventoryBalance balance = inventoryBalanceRepository.findByProductId(form.getProductId())
                .orElseGet(() -> createBalance(form.getProductId()));

        int nextQty = balance.getCurrentQty() - form.getQuantity();
        balance.setCurrentQty(nextQty);
        balance.setLastMovementAt(LocalDateTime.now());
        inventoryBalanceRepository.save(balance);

        StockMovement movement = new StockMovement();
        movement.setMovementType("OUTBOUND");
        movement.setProductId(form.getProductId());
        movement.setQty(form.getQuantity());
        movement.setOccurredAt(form.getOccurredAt().atStartOfDay());
        movement.setNote(form.getReason() + " " + (form.getNote() == null ? "" : form.getNote()));
        movement.setUndone(false);
        stockMovementRepository.save(movement);
    }

    @Transactional
    public void registerTransaction(StockTransactionForm form) {
        Product product = productRepository.findByJanCode(form.getJanCode().trim())
                .orElseThrow(() -> new IllegalArgumentException("指定したJANコードの商品が見つかりません"));
        String note = appendSingleExtraInfo(form.getNote(), form.getAmount(), form.getExpiryDate());
        applyMovement(product.getId(), form.getMovementType(), form.getQuantity(), form.getOccurredAt(), form.getReason(), note);
        if ("INBOUND".equalsIgnoreCase(form.getMovementType()) && form.getExpiryDate() != null) {
            expiryCheckService.registerExpiry(product.getId(), form.getExpiryDate(), form.getQuantity());
        }
    }

    @Transactional
    public int registerBulkBySupplier(Long supplierId,
                                      String movementType,
                                      LocalDate occurredAt,
                                      String reason,
                                      String note,
                                      List<Long> productIds,
                                      Map<Long, Integer> quantities,
                                      Map<Long, LocalDate> expiryDates) {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("対象商品を1件以上選択してください");
        }
        String supplierName = null;
        if (supplierId != null) {
            Supplier supplier = supplierRepository.findById(supplierId).orElse(null);
            supplierName = supplier == null ? null : supplier.getName();
        }

        int count = 0;
        for (Long productId : productIds) {
            if (productId == null) {
                continue;
            }
            Integer qty = quantities.get(productId);
            if (qty == null) {
                continue;
            }
            LocalDate expiryDate = expiryDates == null ? null : expiryDates.get(productId);
            String itemNote = appendBulkExtraInfo(note, supplierName, reason, expiryDate);
            applyMovement(productId, movementType, qty, occurredAt, reason, itemNote);
            if ("INBOUND".equalsIgnoreCase(movementType) && expiryDate != null) {
                expiryCheckService.registerExpiry(productId, expiryDate, qty);
            }
            count++;
        }
        if (count == 0) {
            throw new IllegalArgumentException("有効な対象商品がありません");
        }
        return count;
    }

    @Transactional
    public void undoTodayMovement(Long movementId) {
        StockMovement movement = stockMovementRepository.findById(Objects.requireNonNull(movementId, "movementId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("UNDO対象の移動履歴が見つかりません"));
        if (movement.isUndone()) {
            throw new IllegalArgumentException("既にUNDO済みです");
        }
        LocalDate today = LocalDate.now();
        if (!movement.getOccurredAt().toLocalDate().equals(today)) {
            throw new IllegalArgumentException("UNDOは当日の移動履歴のみ可能です");
        }

        InventoryBalance balance = inventoryBalanceRepository.findByProductId(movement.getProductId())
                .orElseGet(() -> createBalance(movement.getProductId()));
        int nextQty = balance.getCurrentQty() - movement.getQty();
        balance.setCurrentQty(nextQty);
        balance.setLastMovementAt(LocalDateTime.now());
        inventoryBalanceRepository.save(balance);

        movement.setUndone(true);
        movement.setUndoGroupId(System.currentTimeMillis());
        stockMovementRepository.save(movement);
    }

    public List<SupplierProductRow> productsBySupplier(Long supplierId) {
        if (supplierId == null) {
            return List.of();
        }
        List<Long> productIds = productSupplierRepository.findBySupplierId(supplierId).stream()
                .map(ps -> ps.getProductId())
                .distinct()
                .toList();
        if (productIds.isEmpty()) {
            return List.of();
        }
        List<Product> products = productRepository.findAllById(Objects.requireNonNull(productIds, "productIds must not be null")).stream()
                .filter(p -> !p.isDeleted())
                .sorted(Comparator.comparing(Product::getJanCode, Comparator.nullsLast(String::compareTo)))
                .toList();
        return products.stream().map(p -> new SupplierProductRow(
                p.getId(),
                p.getJanCode(),
                p.getProductName(),
                inventoryBalanceRepository.findByProductId(p.getId()).map(InventoryBalance::getCurrentQty).orElse(0),
                p.getBaseStockQty()
        )).toList();
    }

    public String exportHistoryCsv(LocalDate date) {
        LocalDate target = date == null ? LocalDate.now() : date;
        LocalDateTime from = target.atStartOfDay();
        LocalDateTime to = target.plusDays(1).atStartOfDay().minusNanos(1);
        StringBuilder sb = new StringBuilder();
        sb.append("date,movement_type,jan_code,product_name,base_stock_qty,quantity,note,undone\n");
        for (StockMovement movement : stockMovementRepository.findByOccurredAtBetweenOrderByOccurredAtAscIdAsc(from, to)) {
            Product product = productRepository.findById(Objects.requireNonNull(movement.getProductId(), "productId must not be null")).orElse(null);
            String jan = product == null ? "-" : product.getJanCode();
            String productName = product == null ? "(削除済み商品)" : product.getProductName();
            Integer baseStockQty = product == null ? null : product.getBaseStockQty();
            sb.append(target).append(',')
                    .append(movement.getMovementType()).append(',')
                    .append(csv(jan)).append(',')
                    .append(csv(productName)).append(',')
                    .append(baseStockQty == null ? "" : baseStockQty).append(',')
                    .append(movement.getQty()).append(',')
                    .append(csv(movement.getNote())).append(',')
                    .append(movement.isUndone()).append('\n');
        }
        return sb.toString();
    }

    private void applyMovement(Long productId,
                               String movementType,
                               Integer quantity,
                               LocalDate occurredAt,
                               String reason,
                               String noteText) {
        if (occurredAt == null) {
            throw new IllegalArgumentException("日付は必須です");
        }
        if (movementType == null || movementType.isBlank()) {
            throw new IllegalArgumentException("移動区分は必須です");
        }
        InventoryBalance balance = inventoryBalanceRepository.findByProductId(productId)
                .orElseGet(() -> createBalance(productId));
        String normalizedType = movementType.trim().toUpperCase();
        if (!"INBOUND".equals(normalizedType) && !"OUTBOUND".equals(normalizedType) && !"ADJUST".equals(normalizedType)) {
            throw new IllegalArgumentException("移動区分が不正です");
        }
        int currentQty = balance.getCurrentQty();
        int signedQty;
        int nextQty;

        if ("ADJUST".equals(normalizedType)) {
            if (quantity == null) {
                throw new IllegalArgumentException("数量は必須です");
            }
            signedQty = quantity;
            nextQty = currentQty + signedQty;
        } else {
            if (quantity == null || quantity <= 0) {
                throw new IllegalArgumentException("入出庫の数量は1以上の整数で入力してください");
            }
            signedQty = "OUTBOUND".equals(normalizedType) ? -quantity : quantity;
            nextQty = currentQty + signedQty;
        }

        balance.setCurrentQty(nextQty);
        balance.setLastMovementAt(LocalDateTime.now());
        inventoryBalanceRepository.save(balance);

        StockMovement movement = new StockMovement();
        movement.setMovementType(normalizedType);
        movement.setProductId(productId);
        movement.setQty(signedQty);
        movement.setOccurredAt(occurredAt.atStartOfDay());
        String note = reason + (noteText == null || noteText.isBlank() ? "" : " " + noteText.trim());
        if ("ADJUST".equals(normalizedType)) {
            note = note + " (調整差分: " + signedQty + ", 調整後在庫: " + nextQty + ")";
        }
        movement.setNote(note);
        movement.setUndone(false);
        stockMovementRepository.save(movement);
    }

    public ProductInfo findProductInfoByJan(String janCode) {
        if (janCode == null || janCode.isBlank()) {
            return null;
        }
        Product product = productRepository.findByJanCode(janCode.trim()).orElse(null);
        if (product == null) {
            return null;
        }
        int currentQty = inventoryBalanceRepository.findByProductId(product.getId())
                .map(InventoryBalance::getCurrentQty)
                .orElse(0);
        return new ProductInfo(product.getId(), product.getJanCode(), product.getProductCode(), product.getProductName(), currentQty);
    }

    public List<StockHistoryRow> historyByDate(LocalDate date) {
        LocalDate target = date == null ? LocalDate.now() : date;
        LocalDateTime from = target.atStartOfDay();
        LocalDateTime to = target.plusDays(1).atStartOfDay().minusNanos(1);

        List<StockHistoryRow> rows = new ArrayList<>();
        for (StockMovement movement : stockMovementRepository.findByOccurredAtBetweenOrderByOccurredAtDescIdDesc(from, to)) {
            Product product = productRepository.findById(Objects.requireNonNull(movement.getProductId(), "productId must not be null")).orElse(null);
            String jan = product == null ? "-" : product.getJanCode();
            String productName = product == null ? "(削除済み商品)" : product.getProductName();
            Integer baseStockQty = product == null ? null : product.getBaseStockQty();
            rows.add(new StockHistoryRow(
                    movement.getId(),
                    movement.getOccurredAt().toLocalDate(),
                    movement.getMovementType(),
                    jan,
                    productName,
                    baseStockQty,
                    movement.getQty(),
                    movement.getNote(),
                    movement.isUndone()));
        }
        return rows;
    }

    public Page<StockHistoryRow> historyPageByDate(LocalDate date, int page, int size) {
        LocalDate target = date == null ? LocalDate.now() : date;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        LocalDateTime from = target.atStartOfDay();
        LocalDateTime to = target.plusDays(1).atStartOfDay().minusNanos(1);
        Page<StockMovement> movementPage = stockMovementRepository.findByOccurredAtBetween(
                from, to, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt", "id")));
        return movementPage.map(movement -> {
            Product product = productRepository.findById(Objects.requireNonNull(movement.getProductId(), "productId must not be null")).orElse(null);
            String jan = product == null ? "-" : product.getJanCode();
            String productName = product == null ? "(削除済み商品)" : product.getProductName();
            Integer baseStockQty = product == null ? null : product.getBaseStockQty();
            return new StockHistoryRow(
                    movement.getId(),
                    movement.getOccurredAt().toLocalDate(),
                    movement.getMovementType(),
                    jan,
                    productName,
                    baseStockQty,
                    movement.getQty(),
                    movement.getNote(),
                    movement.isUndone());
        });
    }

    @Transactional
    public int deleteHistoryMovementsByDate(LocalDate date, List<Long> movementIds) {
        if (movementIds == null || movementIds.isEmpty()) {
            throw new IllegalArgumentException("削除対象の移動履歴を1件以上選択してください");
        }
        LocalDate target = date == null ? LocalDate.now() : date;
        int deletedCount = 0;
        for (Long movementId : movementIds) {
            if (movementId == null) {
                continue;
            }
            StockMovement movement = stockMovementRepository.findById(movementId).orElse(null);
            if (movement == null) {
                continue;
            }
            if (!movement.getOccurredAt().toLocalDate().equals(target)) {
                continue;
            }
            stockMovementRepository.delete(movement);
            deletedCount++;
        }
        if (deletedCount == 0) {
            throw new IllegalArgumentException("削除可能な移動履歴がありません");
        }
        return deletedCount;
    }

    public List<StockRow> stockRows() {
        List<StockRow> rows = new ArrayList<>();
        for (Product product : productRepository.findAll()) {
            int qty = inventoryBalanceRepository.findByProductId(product.getId())
                    .map(InventoryBalance::getCurrentQty)
                    .orElse(0);
            rows.add(new StockRow(product.getId(), product.getProductCode(), product.getProductName(), qty,
                    product.getBaseStockQty()));
        }
        return rows;
    }

    private InventoryBalance createBalance(Long productId) {
        InventoryBalance balance = new InventoryBalance();
        balance.setProductId(productId);
        balance.setCurrentQty(0);
        balance.setLastMovementAt(LocalDateTime.now());
        return balance;
    }

    public record StockRow(Long productId, String productCode, String productName, Integer currentQty, Integer baseStockQty) {}

    public record ProductInfo(Long productId, String janCode, String productCode, String productName, Integer currentQty) {}

    public record StockHistoryRow(Long id, LocalDate date, String movementType, String janCode, String productName,
                                  Integer baseStockQty,
                                  Integer quantity, String note, boolean undone) {}

    public record SupplierProductRow(Long productId, String janCode, String productName, Integer currentQty, Integer baseStockQty) {}

    private String appendSupplierInNoteIfNeeded(String reason, String note, String supplierName) {
        if (!"仕入".equals(reason) || supplierName == null || supplierName.isBlank()) {
            return note;
        }
        String supplierPart = "仕入先: " + supplierName.trim();
        if (note == null || note.isBlank()) {
            return supplierPart;
        }
        return note.trim() + " / " + supplierPart;
    }

    private String appendSingleExtraInfo(String note, Integer amount, LocalDate expiryDate) {
        StringBuilder sb = new StringBuilder();
        if (note != null && !note.isBlank()) {
            sb.append(note.trim());
        }
        if (amount != null) {
            if (sb.length() > 0) {
                sb.append(" / ");
            }
            sb.append("金額: ").append(amount);
        }
        if (expiryDate != null) {
            if (sb.length() > 0) {
                sb.append(" / ");
            }
            sb.append("賞味期限: ").append(formatYmdSlash(expiryDate));
        }
        return sb.toString();
    }

    private String appendBulkExtraInfo(String note, String supplierName, String reason, LocalDate expiryDate) {
        String base = appendSupplierInNoteIfNeeded(reason, note, supplierName);
        if (expiryDate == null) {
            return base;
        }
        if (base == null || base.isBlank()) {
            return "賞味期限: " + formatYmdSlash(expiryDate);
        }
        return base + " / 賞味期限: " + formatYmdSlash(expiryDate);
    }

    private String formatYmdSlash(LocalDate date) {
        return String.format("%04d/%02d/%02d", date.getYear(), date.getMonthValue(), date.getDayOfMonth());
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        boolean needsQuote = escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r");
        return needsQuote ? "\"" + escaped + "\"" : escaped;
    }
}
