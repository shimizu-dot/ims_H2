package com.example.IMS.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.IMS.aop.Auditable;
import com.example.IMS.entity.ActionLog;
import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.ProductSupplier;
import com.example.IMS.form.ProductForm;
import com.example.IMS.mapper.ProductPagingMapper;
import com.example.IMS.mapper.ProductSearchMapper;
import com.example.IMS.model.ProductListRow;
import com.example.IMS.model.ProductSearchRow;
import com.example.IMS.repository.ActionLogRepository;
import com.example.IMS.repository.CategoryRepository;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.ProductSupplierRepository;
import com.example.IMS.repository.ShelfLocationRepository;
import com.example.IMS.repository.SupplierRepository;
import com.example.IMS.repository.UnitSettingRepository;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final ProductSupplierRepository productSupplierRepository;
    private final ProductSearchMapper productSearchMapper;
    private final ProductPagingMapper productPagingMapper;
    private final ActionLogRepository actionLogRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;
    private final CategoryRepository categoryRepository;
    private final ShelfLocationRepository shelfLocationRepository;
    private final SupplierRepository supplierRepository;
    private final UnitSettingRepository unitSettingRepository;
    private final AuditLogService auditLogService;
    private final DbIdentityResetService dbIdentityResetService;
    private final JdbcTemplate jdbcTemplate;

    public ProductService(ProductRepository productRepository,
                          ProductSupplierRepository productSupplierRepository,
                          ProductSearchMapper productSearchMapper,
                          ProductPagingMapper productPagingMapper,
                          ActionLogRepository actionLogRepository,
                          InventoryBalanceRepository inventoryBalanceRepository,
                          CategoryRepository categoryRepository,
                          ShelfLocationRepository shelfLocationRepository,
                          SupplierRepository supplierRepository,
                          UnitSettingRepository unitSettingRepository,
                          AuditLogService auditLogService,
                          DbIdentityResetService dbIdentityResetService,
                          JdbcTemplate jdbcTemplate) {
        this.productRepository = productRepository;
        this.productSupplierRepository = productSupplierRepository;
        this.productSearchMapper = productSearchMapper;
        this.productPagingMapper = productPagingMapper;
        this.actionLogRepository = actionLogRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
        this.categoryRepository = categoryRepository;
        this.shelfLocationRepository = shelfLocationRepository;
        this.supplierRepository = supplierRepository;
        this.unitSettingRepository = unitSettingRepository;
        this.auditLogService = auditLogService;
        this.dbIdentityResetService = dbIdentityResetService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public Page<ProductListRow> findPage(Pageable pageable, String sortColumn, String sortDirection) {
        ensureDiscontinuedColumn();
        long total = productPagingMapper.countAll();
        List<ProductListRow> rows = productPagingMapper.findPage(
                pageable.getPageSize(),
                pageable.getOffset(),
                sortColumn,
                sortDirection);
        List<ProductListRow> safeRows = rows == null ? Collections.emptyList() : rows;
        return new PageImpl<>(Objects.requireNonNull(safeRows, "rows must not be null"), pageable, total);
    }

    @Transactional(readOnly = true)
    public List<ProductSearchRow> search(String janCode, String productName) {
        ensureDiscontinuedColumn();
        return productSearchMapper.search(trim(janCode), trim(productName));
    }

    @Transactional(readOnly = true)
    public @NonNull Product findById(Long id) {
        return Objects.requireNonNull(
                productRepository.findById(Objects.requireNonNull(id, "id must not be null"))
                        .orElseThrow(() -> new IllegalArgumentException("商品が見つかりません")),
                "product must not be null");
    }

    @Transactional(readOnly = true)
    public List<Product> findEcTargetProducts() {
        return productRepository.findByEcCheckTrueAndDeletedFalseAndDiscontinuedFalseOrderByProductNameAsc();
    }

    @Transactional(readOnly = true)
    public List<ProductSupplier> findSuppliersByProductId(Long productId) {
        return productSupplierRepository.findByProductId(productId);
    }

    @Transactional(readOnly = true)
    public String previewNextProductCode() {
        Long lastId = productRepository.findTopByOrderByIdDesc().map(Product::getId).orElse(0L);
        return formatProductCode(lastId + 1L);
    }

    @Transactional(readOnly = true)
    public boolean hasAnyData() {
        return productRepository.count() > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAllForImport() {
        productSupplierRepository.deleteAll();
        productRepository.deleteAll();
    }

    @Transactional(rollbackFor = Exception.class)
    @Auditable(action = "PRODUCT_CREATE", entityType = "products")
    public void create(ProductForm form) {
        try {
            ensureDiscontinuedColumn();
            if (productRepository.existsByJanCode(form.getJanCode().trim())) {
                throw new IllegalArgumentException("既に同名のJANコードです");
            }
            Product product = new Product();
            product.setProductCode(generateUniqueProductCode());
            applyForm(product, form);
            product.setDeleted(false);
            product.setDiscontinued(false);
            productRepository.save(Objects.requireNonNull(product, "product must not be null"));

            saveSuppliers(product.getId(), form);
            saveHistoryLog("PRODUCT_CREATE", product.getId(), "商品を登録しました");
        } catch (Exception ex) {
            auditLogService.recordFailure("PRODUCT_CREATE_FAILED", "products", null, ex.getMessage());
            throw rethrow(ex);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Auditable(action = "PRODUCT_UPDATE", entityType = "products")
    public void update(Long id, ProductForm form) {
        try {
            if (productRepository.existsByJanCodeAndIdNot(form.getJanCode().trim(), id)) {
                throw new IllegalArgumentException("既に同名のJANコードです");
            }
            Product product = findById(Objects.requireNonNull(id, "id must not be null"));
            applyForm(product, form);
            productRepository.save(product);

            productSupplierRepository.deleteByProductId(id);
            saveSuppliers(id, form);
            saveHistoryLog("PRODUCT_UPDATE", id, "商品を更新しました");
        } catch (Exception ex) {
            auditLogService.recordFailure("PRODUCT_UPDATE_FAILED", "products", id, ex.getMessage());
            throw rethrow(ex);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Auditable(action = "PRODUCT_DELETE", entityType = "products")
    public void delete(Long id) {
        try {
            productRepository.deleteById(Objects.requireNonNull(id, "id must not be null"));
            saveHistoryLog("PRODUCT_DELETE", id, "商品を削除しました");
        } catch (Exception ex) {
            auditLogService.recordFailure("PRODUCT_DELETE_FAILED", "products", id, ex.getMessage());
            throw rethrow(ex);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Auditable(action = "PRODUCT_BULK_DELETE", entityType = "products")
    public int deleteByIds(List<Long> ids) {
        try {
            if (ids == null || ids.isEmpty()) {
                return 0;
            }
            int deleted = 0;
            for (Long id : ids) {
                if (id == null) {
                    continue;
                }
                if (productRepository.existsById(id)) {
                    productRepository.deleteById(Objects.requireNonNull(id, "id must not be null"));
                    deleted++;
                }
            }
            saveHistoryLog("PRODUCT_BULK_DELETE", null, "商品を一括削除しました: " + deleted + "件");
            return deleted;
        } catch (Exception ex) {
            auditLogService.recordFailure("PRODUCT_BULK_DELETE_FAILED", "products", null, ex.getMessage());
            throw rethrow(ex);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Auditable(action = "PRODUCT_DISCONTINUE", entityType = "products")
    public void discontinue(Long id) {
        try {
            Product product = findById(Objects.requireNonNull(id, "id must not be null"));
            product.setDiscontinued(true);
            productRepository.save(product);
            saveHistoryLog("PRODUCT_DISCONTINUE", id, "商品を廃番にしました");
        } catch (Exception ex) {
            auditLogService.recordFailure("PRODUCT_DISCONTINUE_FAILED", "products", id, ex.getMessage());
            throw rethrow(ex);
        }
    }

    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("jan_code,product_name,image_path,spec,category_id,shelf_location_id,purchase_price,selling_price,base_stock_qty,current_qty,stock_unit,supplier_id,order_unit,unit_conversion_factor,ec_check\n");
        for (Product p : productRepository.findAll()) {
            Long supplierId = productSupplierRepository.findByProductIdOrderByPrimarySupplierDescIdAsc(p.getId()).stream()
                    .map(ProductSupplier::getSupplierId)
                    .findFirst()
                    .orElse(null);
            Integer currentQty = inventoryBalanceRepository.findByProductId(p.getId())
                    .map(balance -> balance.getCurrentQty() == null ? 0 : balance.getCurrentQty())
                    .orElse(0);

            sb.append(csv(p.getJanCode())).append(',')
                    .append(csv(p.getProductName())).append(',')
                    .append(csv(p.getImagePath())).append(',')
                    .append(csv(p.getSpec())).append(',')
                    .append(p.getCategoryId()).append(',')
                    .append(p.getShelfLocationId() == null ? "" : p.getShelfLocationId()).append(',')
                    .append(p.getPurchasePrice().intValue()).append(',')
                    .append(p.getSellingPrice().intValue()).append(',')
                    .append(p.getBaseStockQty()).append(',')
                    .append(currentQty).append(',')
                    .append(csv(p.getStockUnit())).append(',')
                    .append(supplierId == null ? "" : supplierId).append(',')
                    .append(csv(p.getOrderUnit())).append(',')
                    .append(p.getUnitConversionFactor()).append(',')
                    .append(p.isEcCheck()).append('\n');
        }
        return sb.toString();
    }

    @Transactional(rollbackFor = Exception.class)
    public int importCsv(MultipartFile file) {
        return importCsvDetailed(file).count();
    }

    @Transactional(rollbackFor = Exception.class)
    public CsvImportResult importCsvDetailed(MultipartFile file) {
        try {
            ensureDiscontinuedColumn();
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("インポートファイルが空です");
            }
            // Product import endpoint can run without bulk-clear flow,
            // so always resync identities before inserting.
            dbIdentityResetService.resetForTargets(List.of("products"));
            validateMasterDataForProductImport();

            String csv;
            try {
                csv = new String(file.getBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalArgumentException("CSVファイルの読み込みに失敗しました");
            }

            int count = 0;
            List<String> warnings = new ArrayList<>();
            try (BufferedReader br = new BufferedReader(new StringReader(csv))) {
                String line;
                int row = 0;
                Map<String, Integer> headerMap = null;
                while ((line = br.readLine()) != null) {
                    row++;
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                    if (line.isBlank()) {
                        continue;
                    }
                    if (row == 1) {
                        if (!line.toLowerCase().startsWith("jan_code,")) {
                            throw new IllegalArgumentException("商品CSVはヘッダー行（jan_code から開始）が必要です");
                        }
                        headerMap = buildHeaderMap(line);
                        validateProductHeader(headerMap);
                        continue;
                    }
                    try {
                        String[] c = line.split(",", -1);
                        if (c.length < 11) {
                            throw new IllegalArgumentException("CSVの列数が不足しています");
                        }

                        int idxJanCode = 0;
                        int idxProductName = 1;
                        int idxImagePath = 2;
                        int idxSpec = 3;
                        int idxCategoryId = 4;
                        int idxShelfLocationId = -1;
                        int idxPurchasePrice;
                        int idxSellingPrice;
                        int idxBaseStockQty;
                        int idxCurrentQty = -1;
                        int idxStockUnit;
                        int idxSupplierId = -1;
                        int idxOrderUnit;
                        int idxUnitConversionFactor;
                        int idxEcCheck = -1;

                        if (c.length >= 15) {
                            // jan,product,image,spec,category,shelf,purchase,selling,base,current,stock,supplier,order,factor
                            idxShelfLocationId = 5;
                            idxPurchasePrice = 6;
                            idxSellingPrice = 7;
                            idxBaseStockQty = 8;
                            idxCurrentQty = 9;
                            idxStockUnit = 10;
                            idxSupplierId = 11;
                            idxOrderUnit = 12;
                            idxUnitConversionFactor = 13;
                            idxEcCheck = 14;
                        } else if (c.length == 13) {
                            // legacy: jan,product,image,spec,category,shelf,purchase,selling,base,stock,supplier,order,factor
                            idxShelfLocationId = 5;
                            idxPurchasePrice = 6;
                            idxSellingPrice = 7;
                            idxBaseStockQty = 8;
                            idxStockUnit = 9;
                            idxSupplierId = 10;
                            idxOrderUnit = 11;
                            idxUnitConversionFactor = 12;
                        } else if (c.length == 12) {
                            // legacy: jan,product,image,spec,category,shelf,purchase,selling,base,stock,order,factor
                            idxShelfLocationId = 5;
                            idxPurchasePrice = 6;
                            idxSellingPrice = 7;
                            idxBaseStockQty = 8;
                            idxStockUnit = 9;
                            idxOrderUnit = 10;
                            idxUnitConversionFactor = 11;
                        } else {
                            // minimum: jan,product,image,spec,category,purchase,selling,base,stock,order,factor
                            idxPurchasePrice = 5;
                            idxSellingPrice = 6;
                            idxBaseStockQty = 7;
                            idxStockUnit = 8;
                            idxOrderUnit = 9;
                            idxUnitConversionFactor = 10;
                        }

                        if (headerMap != null && !headerMap.isEmpty()) {
                            idxJanCode = headerMap.getOrDefault("jan_code", idxJanCode);
                            idxProductName = headerMap.getOrDefault("product_name", idxProductName);
                            idxImagePath = headerMap.getOrDefault("image_path", idxImagePath);
                            idxSpec = headerMap.getOrDefault("spec", idxSpec);
                            idxCategoryId = headerMap.getOrDefault("category_id", idxCategoryId);
                            idxShelfLocationId = headerMap.getOrDefault("shelf_location_id", idxShelfLocationId);
                            idxPurchasePrice = headerMap.getOrDefault("purchase_price", idxPurchasePrice);
                            idxSellingPrice = headerMap.getOrDefault("selling_price", idxSellingPrice);
                            idxBaseStockQty = headerMap.getOrDefault("base_stock_qty", idxBaseStockQty);
                            idxCurrentQty = headerMap.getOrDefault("current_qty", idxCurrentQty);
                            idxStockUnit = headerMap.getOrDefault("stock_unit", idxStockUnit);
                            idxSupplierId = headerMap.getOrDefault("supplier_id", idxSupplierId);
                            idxOrderUnit = headerMap.getOrDefault("order_unit", idxOrderUnit);
                            idxUnitConversionFactor = headerMap.getOrDefault("unit_conversion_factor", idxUnitConversionFactor);
                            idxEcCheck = headerMap.getOrDefault("ec_check", idxEcCheck);
                        }

                        Product p = new Product();
                        p.setProductCode(generateUniqueProductCode());
                        p.setJanCode(requireValue(c, idxJanCode, row, "JANコード"));
                        p.setProductName(requireValue(c, idxProductName, row, "商品名"));
                        p.setImagePath(resolveImagePath(defaultString(c, idxImagePath)));
                        p.setSpec(requireValue(c, idxSpec, row, "規格"));
                        p.setCategoryId(parseLong(requireValue(c, idxCategoryId, row, "category_id"), "category_id", row));
                        if (idxShelfLocationId >= 0 && idxShelfLocationId < c.length && !c[idxShelfLocationId].trim().isEmpty()) {
                            p.setShelfLocationId(parseLong(c[idxShelfLocationId].trim(), "shelf_location_id", row));
                        }
                        p.setPurchasePrice(java.math.BigDecimal.valueOf(parseInt(requireValue(c, idxPurchasePrice, row, "purchase_price"), "purchase_price", row)));
                        p.setSellingPrice(java.math.BigDecimal.valueOf(parseInt(requireValue(c, idxSellingPrice, row, "selling_price"), "selling_price", row)));
                        p.setBaseStockQty(parseInt(requireValue(c, idxBaseStockQty, row, "base_stock_qty"), "base_stock_qty", row));
                        p.setStockUnit(requireValue(c, idxStockUnit, row, "stock_unit"));
                        p.setOrderUnit(requireValue(c, idxOrderUnit, row, "order_unit"));
                        p.setUnitConversionFactor(parseInt(requireValue(c, idxUnitConversionFactor, row, "unit_conversion_factor"), "unit_conversion_factor", row));
                        p.setEcCheck(idxEcCheck >= 0 && idxEcCheck < c.length && parseBooleanCsv(c[idxEcCheck]));
                        p.setDeleted(false);
                        p.setDiscontinued(false);
                        validateMasterReferences(p, idxSupplierId, c, row);
                        productRepository.save(p);

                        int currentQty = 0;
                        if (idxCurrentQty >= 0 && idxCurrentQty < c.length && !c[idxCurrentQty].trim().isEmpty()) {
                            currentQty = parseInt(c[idxCurrentQty].trim(), "current_qty", row);
                        }
                        InventoryBalance balance = inventoryBalanceRepository.findByProductId(p.getId())
                                .orElseGet(InventoryBalance::new);
                        balance.setProductId(p.getId());
                        balance.setCurrentQty(currentQty);
                        inventoryBalanceRepository.save(balance);

                        if (idxSupplierId >= 0 && idxSupplierId < c.length) {
                            String supplierIdRaw = c[idxSupplierId].trim();
                            if (!supplierIdRaw.isEmpty()) {
                                ProductSupplier ps = new ProductSupplier();
                                ps.setProductId(p.getId());
                                ps.setSupplierId(parseLong(supplierIdRaw, "supplier_id", row));
                                ps.setPurchasePrice(p.getPurchasePrice());
                                ps.setOrderUnit(p.getOrderUnit());
                                ps.setUnitConversionFactor(p.getUnitConversionFactor());
                                ps.setPrimarySupplier(true);
                                productSupplierRepository.save(ps);
                            }
                        }
                        count++;
                    } catch (Exception rowEx) {
                        warnings.add(row + "行目: " + safeRowMessage(rowEx));
                    }
                }
            } catch (IOException | NumberFormatException e) {
                throw new IllegalArgumentException("CSVファイルの読み込みに失敗しました");
            }
            if (!warnings.isEmpty()) {
                saveHistoryLog("PRODUCT_IMPORT", null, "商品CSVをインポートしました: " + count + "件 / エラー: " + warnings.size() + "件");
            } else {
                saveHistoryLog("PRODUCT_IMPORT", null, "商品CSVをインポートしました: " + count + "件");
            }
            return new CsvImportResult(count, warnings);
        } catch (Exception ex) {
            auditLogService.recordFailure("PRODUCT_IMPORT_FAILED", "products", null, ex.getMessage());
            throw rethrow(ex);
        }
    }

    private Map<String, Integer> buildHeaderMap(String headerLine) {
        Map<String, Integer> map = new HashMap<>();
        String[] headers = headerLine.split(",", -1);
        for (int i = 0; i < headers.length; i++) {
            String key = headers[i] == null ? "" : headers[i].trim().toLowerCase();
            if (!key.isEmpty()) {
                map.put(key, i);
            }
        }
        return map;
    }

    private String requireValue(String[] columns, int index, int row, String fieldName) {
        if (index < 0 || index >= columns.length) {
            throw new IllegalArgumentException(fieldName + " が不足しています");
        }
        String value = columns[index] == null ? "" : columns[index].trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " が未入力です");
        }
        return value;
    }

    private String defaultString(String[] columns, int index) {
        if (index < 0 || index >= columns.length || columns[index] == null) {
            return "";
        }
        return columns[index].trim();
    }

    private Long parseLong(String value, String fieldName, int row) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " が不正です: " + value + " (" + row + "行目)");
        }
    }

    private Integer parseInt(String value, String fieldName, int row) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " が不正です: " + value + " (" + row + "行目)");
        }
    }

    private String safeRowMessage(Exception ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "不明なエラー" : message;
    }
    private void validateMasterDataForProductImport() {
        if (supplierRepository.count() == 0) {
            throw new IllegalArgumentException("商品インポートの前に、仕入先マスタを先にインポートしてください");
        }
        if (categoryRepository.count() == 0) {
            throw new IllegalArgumentException("商品インポートの前に、カテゴリマスタを先にインポートしてください");
        }
        if (shelfLocationRepository.count() == 0) {
            throw new IllegalArgumentException("商品インポートの前に、棚マスタを先にインポートしてください");
        }
        if (unitSettingRepository.count() == 0) {
            throw new IllegalArgumentException("商品インポートの前に、単位マスタを先にインポートしてください");
        }
    }
    private void validateProductHeader(Map<String, Integer> headerMap) {
        List<String> required = List.of(
                "jan_code", "product_name", "spec",
                "category_id", "shelf_location_id",
                "stock_unit", "order_unit", "supplier_id");
        for (String key : required) {
            if (!headerMap.containsKey(key)) {
                throw new IllegalArgumentException("商品CSVヘッダー不足: " + key + "。最新エクスポートCSVのヘッダーを使用してください");
            }
        }
    }

    private void validateMasterReferences(Product p, int idxSupplierId, String[] c, int row) {
        Long categoryId = Objects.requireNonNull(p.getCategoryId(), "categoryId must not be null");
        if (!categoryRepository.existsById(categoryId)) {
            throw new IllegalArgumentException("カテゴリIDが不正です: " + categoryId + " (" + row + "行目)");
        }
        Long shelfLocationId = p.getShelfLocationId();
        if (shelfLocationId == null || !shelfLocationRepository.existsById(Objects.requireNonNull(shelfLocationId, "shelfLocationId must not be null"))) {
            throw new IllegalArgumentException("棚番IDが不正です: " + shelfLocationId + " (" + row + "行目)");
        }
        if (!unitSettingRepository.existsByUnitNameAndDeletedFalse(p.getStockUnit())) {
            throw new IllegalArgumentException("在庫単位が不正です: " + p.getStockUnit() + " (" + row + "行目)");
        }
        if (!unitSettingRepository.existsByUnitNameAndDeletedFalse(p.getOrderUnit())) {
            throw new IllegalArgumentException("発注単位が不正です: " + p.getOrderUnit() + " (" + row + "行目)");
        }
        if (idxSupplierId < 0 || idxSupplierId >= c.length || c[idxSupplierId].trim().isEmpty()) {
            throw new IllegalArgumentException("supplier_id は必須です (" + row + "行目)");
        }
        Long supplierId = Long.parseLong(c[idxSupplierId].trim());
        if (!supplierRepository.existsById(supplierId)) {
            throw new IllegalArgumentException("仕入先IDが不正です: " + supplierId + " (" + row + "行目)");
        }
    }

    private void applyForm(Product product, ProductForm form) {
        product.setJanCode(form.getJanCode());
        product.setProductName(form.getProductName());
        product.setImagePath(resolveImagePath(form.getImagePath()));
        product.setSpec(form.getSpec());
        product.setCategoryId(form.getCategoryId());
        product.setShelfLocationId(form.getShelfLocationId());
        product.setPurchasePrice(java.math.BigDecimal.valueOf(form.getPurchasePrice()));
        product.setSellingPrice(java.math.BigDecimal.valueOf(form.getSellingPrice()));
        product.setBaseStockQty(form.getBaseStockQty());
        product.setStockUnit(form.getStockUnit());
        product.setOrderUnit(form.getOrderUnit());
        product.setUnitConversionFactor(form.getUnitConversionFactor());
        product.setEcCheck(form.isEcCheck());
    }

    private void saveSuppliers(Long productId, ProductForm form) {
        for (int i = 0; i < form.getSupplierIds().size(); i++) {
            Long supplierId = form.getSupplierIds().get(i);
            if (supplierId == null) {
                continue;
            }
            Integer supplierPrice = i < form.getSupplierPurchasePrices().size() ? form.getSupplierPurchasePrices().get(i) : null;
            String supplierOrderUnit = i < form.getSupplierOrderUnits().size() ? form.getSupplierOrderUnits().get(i) : null;
            Integer supplierFactor = i < form.getSupplierUnitConversionFactors().size() ? form.getSupplierUnitConversionFactors().get(i) : null;
            if (supplierPrice == null || supplierOrderUnit == null || supplierOrderUnit.isBlank() || supplierFactor == null) {
                continue;
            }
            ProductSupplier ps = new ProductSupplier();
            ps.setProductId(productId);
            ps.setSupplierId(supplierId);
            ps.setPurchasePrice(java.math.BigDecimal.valueOf(supplierPrice));
            ps.setOrderUnit(supplierOrderUnit);
            ps.setUnitConversionFactor(supplierFactor);
            ps.setPrimarySupplier(i == 0);
            productSupplierRepository.save(ps);
        }
    }

    private void saveHistoryLog(String actionType, Long targetId, String message) {
        ActionLog history = new ActionLog();
        history.setActionGroupId(System.currentTimeMillis());
        history.setActionType(actionType);
        history.setTargetTable("products");
        history.setTargetId(targetId);
        history.setBeforeDataJson(null);
        history.setAfterDataJson(message);
        history.setUndoable(true);
        actionLogRepository.save(history);
    }

    private RuntimeException rethrow(Exception ex) {
        if (ex instanceof RuntimeException runtimeException) {
            return runtimeException;
        }
        return new IllegalStateException(ex.getMessage(), ex);
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        boolean needsQuote = escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r");
        return needsQuote ? "\"" + escaped + "\"" : escaped;
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String resolveImagePath(String imagePath) {
        String normalized = trim(imagePath);
        if (normalized == null || normalized.isBlank()) {
            return "/data-samples/sample.jpeg";
        }
        return normalized;
    }

    private String generateUniqueProductCode() {
        long candidate = productRepository.findTopByOrderByIdDesc().map(Product::getId).orElse(0L) + 1L;
        String code = formatProductCode(candidate);
        while (productRepository.existsByProductCode(code)) {
            candidate++;
            code = formatProductCode(candidate);
        }
        return code;
    }

    private String formatProductCode(long seq) {
        return String.format("PRD-%06d", seq);
    }

    private void ensureDiscontinuedColumn() {
        jdbcTemplate.execute("ALTER TABLE products ADD COLUMN IF NOT EXISTS discontinued BOOLEAN NOT NULL DEFAULT FALSE");
        jdbcTemplate.execute("ALTER TABLE products ADD COLUMN IF NOT EXISTS ec_check BOOLEAN NOT NULL DEFAULT FALSE");
        jdbcTemplate.execute("ALTER TABLE products ALTER COLUMN image_path CLOB");
    }

    private boolean parseBooleanCsv(String raw) {
        if (raw == null) {
            return false;
        }
        String v = raw.trim().toLowerCase();
        return "true".equals(v) || "1".equals(v) || "yes".equals(v) || "y".equals(v) || "on".equals(v);
    }
}
