package com.example.IMS.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.ShelfLocation;
import com.example.IMS.entity.Stocktake;
import com.example.IMS.entity.StocktakeLine;
import com.example.IMS.repository.CategoryRepository;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.ShelfLocationRepository;
import com.example.IMS.repository.StocktakeLineRepository;
import com.example.IMS.repository.StocktakeRepository;

@Service
public class StocktakeService {

    public enum ScopeType {
        ALL, CATEGORY, SHELF
    }

    private final StocktakeRepository stocktakeRepository;
    private final StocktakeLineRepository stocktakeLineRepository;
    private final ProductRepository productRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;
    private final CategoryRepository categoryRepository;
    private final ShelfLocationRepository shelfLocationRepository;
    private final JdbcTemplate jdbcTemplate;

    public StocktakeService(StocktakeRepository stocktakeRepository,
                            StocktakeLineRepository stocktakeLineRepository,
                            ProductRepository productRepository,
                            InventoryBalanceRepository inventoryBalanceRepository,
                            CategoryRepository categoryRepository,
                            ShelfLocationRepository shelfLocationRepository,
                            JdbcTemplate jdbcTemplate) {
        this.stocktakeRepository = stocktakeRepository;
        this.stocktakeLineRepository = stocktakeLineRepository;
        this.productRepository = productRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
        this.categoryRepository = categoryRepository;
        this.shelfLocationRepository = shelfLocationRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Long createWorksheet(ScopeType scopeType, String sortBy, Long categoryId, List<Long> categoryIds, Long shelfId, List<Long> shelfIds, String comment) {
        ensureStocktakeLineNullableColumns();
        validateScope(scopeType, categoryId, categoryIds, shelfId, shelfIds);
        Set<Long> categoryIdSet = normalizeCategoryIds(categoryIds, categoryId);
        Set<Long> shelfIdSet = normalizeShelfIds(shelfIds, shelfId);

        List<Product> products = productRepository.findAll().stream()
                .filter(p -> !p.isDeleted())
                .filter(p -> !p.isDiscontinued())
                .filter(p -> scopeType != ScopeType.CATEGORY || categoryIdSet.isEmpty() || categoryIdSet.contains(p.getCategoryId()))
                .filter(p -> scopeType != ScopeType.SHELF || shelfIdSet.isEmpty() || shelfIdSet.contains(p.getShelfLocationId()))
                .toList();
        if (products.isEmpty()) {
            throw new IllegalArgumentException("対象データがありません");
        }

        Map<Long, InventoryBalance> balances = inventoryBalanceRepository.findAll().stream()
                .collect(Collectors.toMap(InventoryBalance::getProductId, Function.identity(), (a, b) -> a));
        Map<Long, ShelfLocation> shelves = shelfLocationRepository.findAll().stream()
                .collect(Collectors.toMap(ShelfLocation::getId, Function.identity(), (a, b) -> a));

        String normalizedSortBy = normalizeSortBy(sortBy);
        products = sortProducts(products, shelves, normalizedSortBy);

        Stocktake stocktake = new Stocktake();
        stocktake.setStocktakeNo(buildStocktakeNo());
        stocktake.setStocktakeType(scopeType.name());
        stocktake.setTargetCategoryId(scopeType == ScopeType.CATEGORY && categoryIdSet.size() == 1
                ? categoryIdSet.iterator().next() : null);
        stocktake.setTargetLocation(scopeType == ScopeType.SHELF && shelfIdSet.size() == 1
                ? shelfCode(shelves.get(shelfIdSet.iterator().next())) : trim(comment));
        stocktake.setStatus("CREATED");
        stocktake.setStartedAt(LocalDateTime.now());
        stocktakeRepository.save(stocktake);

        for (Product product : products) {
            int systemQty = balances.get(product.getId()) == null ? 0 : nullSafeInt(balances.get(product.getId()).getCurrentQty());
            StocktakeLine line = new StocktakeLine();
            line.setStocktakeId(stocktake.getId());
            line.setProductId(product.getId());
            line.setShelfNo(shelfCode(shelves.get(product.getShelfLocationId())));
            line.setSystemQty(systemQty);
            line.setCountedQty(null);
            line.setDiffQty(null);
            stocktakeLineRepository.save(line);
        }
        return stocktake.getId();
    }

    @Transactional(readOnly = true)
    public List<StocktakeLineRow> previewRows(ScopeType scopeType, List<Long> categoryIds, List<Long> shelfIds) {
        Map<Long, InventoryBalance> balances = inventoryBalanceRepository.findAll().stream()
                .collect(Collectors.toMap(InventoryBalance::getProductId, Function.identity(), (a, b) -> a));
        Map<Long, ShelfLocation> shelves = shelfLocationRepository.findAll().stream()
                .collect(Collectors.toMap(ShelfLocation::getId, Function.identity(), (a, b) -> a));
        Map<Long, String> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(com.example.IMS.entity.Category::getId,
                        com.example.IMS.entity.Category::getCategoryName, (a, b) -> a));
        Set<Long> categoryIdSet = normalizeCategoryIds(categoryIds, null);
        Set<Long> shelfIdSet = normalizeShelfIds(shelfIds, null);

        String sortBy = scopeType == ScopeType.SHELF ? "shelf" : "category";
        List<Product> products = productRepository.findAll().stream()
                .filter(p -> !p.isDeleted())
                .filter(p -> !p.isDiscontinued())
                .filter(p -> scopeType != ScopeType.CATEGORY || categoryIdSet.isEmpty() || categoryIdSet.contains(p.getCategoryId()))
                .filter(p -> scopeType != ScopeType.SHELF || shelfIdSet.isEmpty() || shelfIdSet.contains(p.getShelfLocationId()))
                .toList();
        products = sortProducts(products, shelves, normalizeSortBy(sortBy));

        return products.stream()
                .map(p -> new StocktakeLineRow(
                        p.getId(),
                        p.getShelfLocationId(),
                        shelfCode(shelves.get(p.getShelfLocationId())),
                        categories.getOrDefault(p.getCategoryId(), ""),
                        p.getJanCode(),
                        p.getProductName(),
                        p.getSpec(),
                        p.getStockUnit(),
                        balances.get(p.getId()) == null ? 0 : nullSafeInt(balances.get(p.getId()).getCurrentQty()),
                        null,
                        null,
                        p.getCategoryId(),
                        p.getSellingPrice()))
                .toList();
    }

    @Transactional
    public int importCountedCsv(Long stocktakeId, MultipartFile file) {
        Long safeStocktakeId = Objects.requireNonNull(stocktakeId, "stocktakeId must not be null");
        Stocktake stocktake = stocktakeRepository.findById(safeStocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("棚卸が見つかりません"));
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSVファイルが空です");
        }

        String csv;
        try {
            csv = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("CSV読み込みに失敗しました");
        }

        Map<String, Product> productByJan = productRepository.findAll().stream()
                .filter(p -> p.getJanCode() != null)
                .collect(Collectors.toMap(p -> p.getJanCode().trim(), Function.identity(), (a, b) -> a));

        int updated = 0;
        try (BufferedReader br = new BufferedReader(new StringReader(csv))) {
            String line;
            int row = 0;
            while ((line = br.readLine()) != null) {
                row++;
                if (line != null && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1);
                }
                if (line == null || line.isBlank()) {
                    continue;
                }
                if (row == 1 && line.toLowerCase(Locale.ROOT).contains("jan")) {
                    continue;
                }
                String[] c = line.split(",", -1);
                if (c.length < 2) {
                    throw new IllegalArgumentException("CSV形式が不正です: " + row + "行目");
                }
                String jan = c[0].trim();
                if (jan.isEmpty()) {
                    continue;
                }
                int countedQty;
                try {
                    countedQty = Integer.parseInt(c[1].trim());
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("数量が不正です: " + row + "行目");
                }
                Product product = productByJan.get(jan);
                if (product == null) {
                    continue;
                }
                StocktakeLine lineEntity = stocktakeLineRepository.findByStocktakeIdAndProductId(safeStocktakeId, product.getId()).orElse(null);
                if (lineEntity == null) {
                    continue;
                }
                lineEntity.setCountedQty(countedQty);
                lineEntity.setDiffQty(countedQty - nullSafeInt(lineEntity.getSystemQty()));
                stocktakeLineRepository.save(lineEntity);
                updated++;
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("CSV読み込みに失敗しました");
        }

        stocktake.setStatus("IMPORTED");
        stocktakeRepository.save(stocktake);
        return updated;
    }

    @Transactional
    public void finalizeStocktake(Long stocktakeId) {
        finalizeStocktake(stocktakeId, null, null);
    }

    @Transactional
    public void finalizeStocktake(Long stocktakeId, List<Long> productIds, List<String> countedQtys) {
        Long safeStocktakeId = Objects.requireNonNull(stocktakeId, "stocktakeId must not be null");
        Stocktake stocktake = stocktakeRepository.findById(safeStocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("棚卸が見つかりません"));
        Map<Long, String> inputMap = toInputMap(productIds, countedQtys);
        for (StocktakeLine line : stocktakeLineRepository.findByStocktakeIdOrderByIdAsc(safeStocktakeId)) {
            String raw = inputMap.get(line.getProductId());
            if (raw != null) {
                String v = raw.trim();
                if (v.isEmpty()) {
                    line.setCountedQty(null);
                    line.setDiffQty(null);
                } else {
                    int counted;
                    try {
                        counted = Integer.parseInt(v);
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("数量が不正です: 対象ID " + line.getProductId());
                    }
                    line.setCountedQty(counted);
                    line.setDiffQty(counted - nullSafeInt(line.getSystemQty()));
                }
            } else if (line.getCountedQty() != null) {
                line.setDiffQty(nullSafeInt(line.getCountedQty()) - nullSafeInt(line.getSystemQty()));
            }
            stocktakeLineRepository.save(line);

            if (line.getCountedQty() != null) {
                InventoryBalance balance = inventoryBalanceRepository.findByProductId(line.getProductId()).orElseGet(() -> {
                    InventoryBalance b = new InventoryBalance();
                    b.setProductId(line.getProductId());
                    b.setCurrentQty(0);
                    return b;
                });
                balance.setCurrentQty(line.getCountedQty());
                balance.setLastMovementAt(LocalDateTime.now());
                inventoryBalanceRepository.save(balance);
            }
        }
        stocktake.setStatus("FINALIZED");
        stocktake.setFinalizedAt(LocalDateTime.now());
        stocktakeRepository.save(stocktake);
    }

    @Transactional(readOnly = true)
    public List<StocktakeSummaryRow> listStocktakes() {
        return stocktakeRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(s -> new StocktakeSummaryRow(
                        s.getId(),
                        s.getCreatedAt() == null ? null : s.getCreatedAt().toLocalDate(),
                        s.getTargetLocation(),
                        s.getStocktakeType(),
                        s.getStatus(),
                        s.getTargetCategoryId(),
                        s.getTargetLocation()))
                .toList();
    }

    @Transactional
    public void deleteStocktake(Long stocktakeId) {
        Long safeStocktakeId = Objects.requireNonNull(stocktakeId, "stocktakeId must not be null");
        if (!stocktakeRepository.existsById(safeStocktakeId)) {
            throw new IllegalArgumentException("棚卸データが見つかりません");
        }
        stocktakeLineRepository.deleteByStocktakeId(safeStocktakeId);
        stocktakeRepository.deleteById(safeStocktakeId);
    }

    @Transactional(readOnly = true)
    public StocktakeSheetView getSheet(Long stocktakeId) {
        Stocktake stocktake = stocktakeRepository.findById(Objects.requireNonNull(stocktakeId, "stocktakeId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("棚卸が見つかりません"));
        return buildSheetView(stocktake);
    }

    @Transactional(readOnly = true)
    public List<CategoryPrintGroup> getCategoryPrintGroups(Long stocktakeId) {
        StocktakeSheetView sheet = getSheet(stocktakeId);
        List<CategoryPrintGroup> groups = new ArrayList<>();
        if (!"CATEGORY".equals(sheet.type())) {
            groups.add(new CategoryPrintGroup("", sheet.rows()));
            return groups;
        }
        String currentCategory = null;
        List<StocktakeLineRow> bucket = new ArrayList<>();
        for (StocktakeLineRow row : sheet.rows()) {
            String category = nullSafe(row.categoryName());
            if (currentCategory == null) {
                currentCategory = category;
            }
            if (!currentCategory.equals(category)) {
                groups.add(new CategoryPrintGroup(currentCategory, bucket));
                bucket = new ArrayList<>();
                currentCategory = category;
            }
            bucket.add(row);
        }
        if (!bucket.isEmpty()) {
            groups.add(new CategoryPrintGroup(currentCategory == null ? "" : currentCategory, bucket));
        }
        return groups;
    }

    @Transactional(readOnly = true)
    public String exportSheetCsv(Long stocktakeId) {
        StocktakeSheetView view = getSheet(stocktakeId);
        StringBuilder sb = new StringBuilder();
        sb.append("shelf_no,jan_code,product_name,spec,unit,logical_qty,actual_qty,diff_qty\n");
        for (StocktakeLineRow r : view.rows()) {
            sb.append(csv(r.shelfNo())).append(',')
                    .append(csv(r.janCode())).append(',')
                    .append(csv(r.productName())).append(',')
                    .append(csv(r.spec())).append(',')
                    .append(csv(r.unit())).append(',')
                    .append(r.logicalQty()).append(',')
                    .append(nullableNumber(r.actualQty())).append(',')
                    .append(nullableNumber(r.diffQty())).append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public StocktakeResultView getResult(Long stocktakeId) {
        Stocktake stocktake = stocktakeRepository.findById(Objects.requireNonNull(stocktakeId, "stocktakeId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("棚卸が見つかりません"));
        StocktakeSheetView sheet = getSheet(stocktakeId);
        List<StocktakeResultLine> lines = new ArrayList<>();
        BigDecimal logicalTotalAmount = BigDecimal.ZERO;
        BigDecimal actualTotalAmount = BigDecimal.ZERO;
        BigDecimal diffTotalAmount = BigDecimal.ZERO;
        for (StocktakeLineRow row : sheet.rows()) {
            BigDecimal sellingPrice = row.sellingPrice() == null ? BigDecimal.ZERO : row.sellingPrice();
            int logicalQty = nullSafeInt(row.logicalQty());
            int actualQty = nullSafeInt(row.actualQty());
            int diffQty = nullSafeInt(row.diffQty());
            BigDecimal logicalAmount = sellingPrice.multiply(BigDecimal.valueOf(logicalQty));
            BigDecimal actualAmount = sellingPrice.multiply(BigDecimal.valueOf(actualQty));
            // 差異金額は差異数と単価から算出（実数 - 論理）
            BigDecimal diffAmount = sellingPrice.multiply(BigDecimal.valueOf(diffQty));
            logicalTotalAmount = logicalTotalAmount.add(logicalAmount);
            actualTotalAmount = actualTotalAmount.add(actualAmount);
            diffTotalAmount = diffTotalAmount.add(diffAmount);
            lines.add(new StocktakeResultLine(
                    row.janCode(),
                    row.productName(),
                    row.spec(),
                    row.unit(),
                    actualQty,
                    diffQty,
                    sellingPrice,
                    diffAmount));
        }
        return new StocktakeResultView(
                sheet.stocktakeId(),
                sheet.stocktakeNo(),
                sheet.createdDate(),
                stocktake.getTargetLocation(),
                logicalTotalAmount,
                actualTotalAmount,
                diffTotalAmount,
                lines);
    }

    private StocktakeSheetView buildSheetView(Stocktake stocktake) {
        List<StocktakeLine> lines = stocktakeLineRepository.findByStocktakeIdOrderByIdAsc(stocktake.getId());
        List<Long> productIds = lines.stream().map(StocktakeLine::getProductId).toList();
        Map<Long, Product> products = productRepository.findAllById(Objects.requireNonNull(productIds, "productIds must not be null"))
                .stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        Map<Long, String> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(com.example.IMS.entity.Category::getId,
                        com.example.IMS.entity.Category::getCategoryName, (a, b) -> a));
        List<StocktakeLineRow> rows = lines.stream().map(l -> {
            Product p = products.get(l.getProductId());
            if (p == null) {
                return null;
            }
            return new StocktakeLineRow(
                    p.getId(),
                    p.getShelfLocationId(),
                    l.getShelfNo(),
                    categories.getOrDefault(p.getCategoryId(), ""),
                    p.getJanCode(),
                    p.getProductName(),
                    p.getSpec(),
                    p.getStockUnit(),
                    nullSafeInt(l.getSystemQty()),
                    l.getCountedQty(),
                    l.getDiffQty(),
                    p.getCategoryId(),
                    p.getSellingPrice());
        }).filter(r -> r != null).toList();
        return new StocktakeSheetView(
                stocktake.getId(),
                stocktake.getStocktakeNo(),
                stocktake.getCreatedAt() == null ? null : stocktake.getCreatedAt().toLocalDate(),
                stocktake.getStocktakeType(),
                rows);
    }

    private String normalizeSortBy(String sortBy) {
        if ("shelf".equalsIgnoreCase(sortBy)) {
            return "shelf";
        }
        return "category";
    }

    private List<Product> sortProducts(List<Product> products, Map<Long, ShelfLocation> shelves, String sortBy) {
        if ("shelf".equals(sortBy)) {
            return products.stream()
                    .sorted((a, b) -> {
                        String sa = shelfCode(shelves.get(a.getShelfLocationId()));
                        String sb = shelfCode(shelves.get(b.getShelfLocationId()));
                        int c = sa.compareTo(sb);
                        if (c != 0) return c;
                        return nullSafe(a.getJanCode()).compareTo(nullSafe(b.getJanCode()));
                    })
                    .toList();
        }
        Map<Long, String> categoryNames = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(com.example.IMS.entity.Category::getId,
                        com.example.IMS.entity.Category::getCategoryName, (x, y) -> x));
        return products.stream()
                .sorted((a, b) -> {
                    String ca = nullSafe(categoryNames.get(a.getCategoryId()));
                    String cb = nullSafe(categoryNames.get(b.getCategoryId()));
                    int c = ca.compareTo(cb);
                    if (c != 0) return c;
                    return nullSafe(a.getJanCode()).compareTo(nullSafe(b.getJanCode()));
                })
                .toList();
    }

    private void validateScope(ScopeType scopeType, Long categoryId, List<Long> categoryIds, Long shelfId, List<Long> shelfIds) {
        Set<Long> categoryIdSet = normalizeCategoryIds(categoryIds, categoryId);
        if (scopeType == ScopeType.CATEGORY && !categoryIdSet.isEmpty()) {
            Set<Long> existing = new HashSet<>();
            for (var c : categoryRepository.findAllById(categoryIdSet)) {
                existing.add(c.getId());
            }
            if (!existing.containsAll(categoryIdSet)) {
                throw new IllegalArgumentException("カテゴリ指定が不正です");
            }
        }
        Set<Long> shelfIdSet = normalizeShelfIds(shelfIds, shelfId);
        if (scopeType == ScopeType.SHELF && !shelfIdSet.isEmpty()) {
            Set<Long> existingShelves = new HashSet<>();
            for (var s : shelfLocationRepository.findAllById(shelfIdSet)) {
                existingShelves.add(s.getId());
            }
            if (!existingShelves.containsAll(shelfIdSet)) {
                throw new IllegalArgumentException("棚番指定が不正です");
            }
        }
    }

    private String buildStocktakeNo() {
        return "STK-" + System.currentTimeMillis();
    }

    private String shelfCode(ShelfLocation shelf) {
        return shelf == null ? "-" : shelf.getDisplayCode();
    }

    private String trim(String v) {
        return v == null ? null : v.trim();
    }

    private int nullSafeInt(Integer v) {
        return v == null ? 0 : v;
    }

    private String nullSafe(String v) {
        return v == null ? "" : v;
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        boolean needsQuote = escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r");
        return needsQuote ? "\"" + escaped + "\"" : escaped;
    }

    private String nullableNumber(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private Map<Long, String> toInputMap(List<Long> productIds, List<String> countedQtys) {
        java.util.LinkedHashMap<Long, String> map = new java.util.LinkedHashMap<>();
        if (productIds == null || countedQtys == null) {
            return map;
        }
        int size = Math.min(productIds.size(), countedQtys.size());
        for (int i = 0; i < size; i++) {
            Long productId = productIds.get(i);
            if (productId == null) {
                continue;
            }
            map.put(productId, countedQtys.get(i));
        }
        return map;
    }

    private Set<Long> normalizeCategoryIds(List<Long> categoryIds, Long categoryId) {
        Set<Long> ids = new HashSet<>();
        if (categoryIds != null) {
            for (Long id : categoryIds) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty() && categoryId != null) {
            ids.add(categoryId);
        }
        return ids;
    }

    private Set<Long> normalizeShelfIds(List<Long> shelfIds, Long shelfId) {
        Set<Long> ids = new HashSet<>();
        if (shelfIds != null) {
            for (Long id : shelfIds) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty() && shelfId != null) {
            ids.add(shelfId);
        }
        return ids;
    }

    private void ensureStocktakeLineNullableColumns() {
        List<String> statements = List.of(
                "ALTER TABLE stocktake_lines ALTER COLUMN counted_qty DROP NOT NULL",
                "ALTER TABLE stocktake_lines ALTER COLUMN counted_qty SET NULL",
                "ALTER TABLE stocktake_lines ALTER COLUMN counted_qty INT",
                "ALTER TABLE stocktake_lines ALTER COLUMN diff_qty DROP NOT NULL",
                "ALTER TABLE stocktake_lines ALTER COLUMN diff_qty SET NULL",
                "ALTER TABLE stocktake_lines ALTER COLUMN diff_qty INT"
        );
        for (String sql : statements) {
            try {
                jdbcTemplate.execute(Objects.requireNonNull(sql, "sql must not be null"));
            } catch (Exception ignored) {
                // Ignore SQL dialect/version differences and keep trying fallbacks.
            }
        }
    }

    public record StocktakeSummaryRow(Long id, java.time.LocalDate date, String comment, String type, String status,
                                      Long targetCategoryId, String targetLocation) {}
    public record StocktakeLineRow(Long productId, Long shelfLocationId, String shelfNo, String categoryName, String janCode, String productName, String spec, String unit,
                                   Integer logicalQty, Integer actualQty, Integer diffQty,
                                   Long categoryId, BigDecimal sellingPrice) {}
    public record StocktakeSheetView(Long stocktakeId, String stocktakeNo, java.time.LocalDate createdDate,
                                     String type, List<StocktakeLineRow> rows) {}
    public record StocktakeResultLine(String janCode, String productName, String spec, String unit, Integer actualQty,
                                      Integer diffQty, BigDecimal sellingPrice, BigDecimal diffAmount) {}
    public record StocktakeResultView(Long stocktakeId, String stocktakeNo, java.time.LocalDate date, String comment,
                                      BigDecimal logicalTotalAmount, BigDecimal actualTotalAmount, BigDecimal diffTotalAmount,
                                      List<StocktakeResultLine> rows) {}
    public record CategoryPrintGroup(String categoryName, List<StocktakeLineRow> rows) {}
}


