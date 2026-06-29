package com.example.IMS.controller;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.form.ProductForm;
import com.example.IMS.model.ProductListRow;
import com.example.IMS.repository.CategoryRepository;
import com.example.IMS.repository.ShelfLocationRepository;
import com.example.IMS.repository.SupplierRepository;
import com.example.IMS.repository.UnitSettingRepository;
import com.example.IMS.service.CsvImportResult;
import com.example.IMS.service.ProductService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.validation.Valid;

@Controller
public class ProductController {
    private static final String SORT_BY_JAN = "jan";
    private static final String SORT_BY_PRODUCT_NAME = "productName";
    private static final String SORT_BY_CURRENT_QTY = "currentQty";
    private static final String SORT_DIR_ASC = "asc";
    private static final String SORT_DIR_DESC = "desc";

    private final ProductService productService;
    private final CategoryRepository categoryRepository;
    private final ShelfLocationRepository shelfLocationRepository;
    private final UnitSettingRepository unitSettingRepository;
    private final SupplierRepository supplierRepository;
    private final ObjectMapper objectMapper;

    public ProductController(ProductService productService,
                             CategoryRepository categoryRepository,
                             ShelfLocationRepository shelfLocationRepository,
                             UnitSettingRepository unitSettingRepository,
                             SupplierRepository supplierRepository,
                             ObjectMapper objectMapper) {
        this.productService = productService;
        this.categoryRepository = categoryRepository;
        this.shelfLocationRepository = shelfLocationRepository;
        this.unitSettingRepository = unitSettingRepository;
        this.supplierRepository = supplierRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/products")
    public String list(@PageableDefault(size = 10) Pageable pageable,
                       @RequestParam(name = "sortBy", required = false, defaultValue = SORT_BY_JAN) String sortBy,
                       @RequestParam(name = "sortDir", required = false, defaultValue = SORT_DIR_ASC) String sortDir,
                       Model model) {
        String normalizedSortBy = normalizeSortBy(sortBy);
        String normalizedSortDir = normalizeSortDir(sortDir);
        String sortColumn = sortColumnBy(normalizedSortBy);
        Page<ProductListRow> page = productService.findPage(pageable, sortColumn, normalizedSortDir.toUpperCase());
        model.addAttribute("products", page.getContent());
        model.addAttribute("page", page);
        model.addAttribute("sortBy", normalizedSortBy);
        model.addAttribute("sortDir", normalizedSortDir);
        model.addAttribute("janNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, SORT_BY_JAN));
        model.addAttribute("productNameNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, SORT_BY_PRODUCT_NAME));
        model.addAttribute("currentQtyNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, SORT_BY_CURRENT_QTY));
        return "products/list";
    }

    @GetMapping(value = "/products/search", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public String search(@RequestParam(name = "janCode", required = false) String janCode,
                         @RequestParam(name = "productName", required = false) String productName) throws JsonProcessingException {
        return objectMapper.writeValueAsString(productService.search(janCode, productName));
    }

    @GetMapping("/products/new")
    public String createForm(Model model) {
        ProductForm form = new ProductForm();
        form.setImagePath("/data-samples/sample.jpeg");
        form.setBaseStockQty(1);
        form.getSupplierIds().add(null);
        form.getSupplierPurchasePrices().add(null);
        form.getSupplierOrderUnits().add("");
        form.getSupplierUnitConversionFactors().add(null);
        model.addAttribute("productForm", form);
        populateMasterData(model);
        model.addAttribute("formAction", "/products");
        model.addAttribute("formTitle", "商品登録");
        model.addAttribute("submitLabel", "登録");
        return "products/form";
    }

    @PostMapping("/products")
    public String create(@Valid @ModelAttribute("productForm") ProductForm form, BindingResult bindingResult, Model model) {
        if (form.getSupplierIds() == null || form.getSupplierIds().isEmpty() || form.getSupplierIds().get(0) == null) {
            bindingResult.reject("supplier.required", "仕入先を1件以上設定してください");
        }
        fillPrimarySupplierValues(form);
        if (form.getPurchasePrice() != null && form.getSellingPrice() != null
                && form.getSellingPrice() < form.getPurchasePrice()) {
            bindingResult.rejectValue("sellingPrice", "price.invalid", "販売価格は仕入価格以上で入力してください");
        }

        if (bindingResult.hasErrors()) {
            ensureSupplierRow(form);
            populateMasterData(model);
            model.addAttribute("formAction", "/products");
            model.addAttribute("formTitle", "商品登録");
            model.addAttribute("submitLabel", "登録");
            return "products/form";
        }
        try {
            productService.create(form);
            return "redirect:/products";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("janCode", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            populateMasterData(model);
            model.addAttribute("formAction", "/products");
            model.addAttribute("formTitle", "商品登録");
            model.addAttribute("submitLabel", "登録");
            return "products/form";
        }
    }

    @GetMapping("/products/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        var p = productService.findById(id);
        ProductForm form = new ProductForm();
        form.setJanCode(p.getJanCode());
        form.setProductName(p.getProductName());
        form.setImagePath((p.getImagePath() == null || p.getImagePath().isBlank()) ? "/data-samples/sample.jpeg" : p.getImagePath());
        form.setSpec(p.getSpec());
        form.setCategoryId(p.getCategoryId());
        form.setShelfLocationId(p.getShelfLocationId());
        form.setPurchasePrice(p.getPurchasePrice().intValue());
        form.setSellingPrice(p.getSellingPrice().intValue());
        form.setBaseStockQty(p.getBaseStockQty());
        form.setStockUnit(p.getStockUnit());
        form.setOrderUnit(p.getOrderUnit());
        form.setUnitConversionFactor(p.getUnitConversionFactor());
        form.setEcCheck(p.isEcCheck());
        form.getSupplierIds().clear();
        form.getSupplierPurchasePrices().clear();
        form.getSupplierOrderUnits().clear();
        form.getSupplierUnitConversionFactors().clear();
        var productSuppliers = productService.findSuppliersByProductId(id).stream()
                .sorted(java.util.Comparator
                        .comparing(com.example.IMS.entity.ProductSupplier::isPrimarySupplier)
                        .reversed()
                        .thenComparing(com.example.IMS.entity.ProductSupplier::getId))
                .toList();
        if (productSuppliers.isEmpty()) {
            form.getSupplierIds().add(null);
            form.getSupplierPurchasePrices().add(null);
            form.getSupplierOrderUnits().add("");
            form.getSupplierUnitConversionFactors().add(null);
        } else {
            for (var ps : productSuppliers) {
                form.getSupplierIds().add(ps.getSupplierId());
                form.getSupplierPurchasePrices().add(ps.getPurchasePrice() == null ? null : ps.getPurchasePrice().intValue());
                form.getSupplierOrderUnits().add(ps.getOrderUnit());
                form.getSupplierUnitConversionFactors().add(ps.getUnitConversionFactor());
            }
        }
        model.addAttribute("productForm", form);
        model.addAttribute("productId", id);
        populateMasterData(model);
        model.addAttribute("formAction", "/products/" + id);
        model.addAttribute("formTitle", "商品編集");
        model.addAttribute("submitLabel", "更新");
        return "products/form";
    }

    @PostMapping("/products/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("productForm") ProductForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (form.getSupplierIds() == null || form.getSupplierIds().isEmpty() || form.getSupplierIds().get(0) == null) {
            bindingResult.reject("supplier.required", "仕入先を1件以上設定してください");
        }
        fillPrimarySupplierValues(form);
        if (form.getPurchasePrice() != null && form.getSellingPrice() != null
                && form.getSellingPrice() < form.getPurchasePrice()) {
            bindingResult.rejectValue("sellingPrice", "price.invalid", "販売価格は仕入価格以上で入力してください");
        }
        if (bindingResult.hasErrors()) {
            ensureSupplierRow(form);
            model.addAttribute("productId", id);
            populateMasterData(model);
            model.addAttribute("formAction", "/products/" + id);
            model.addAttribute("formTitle", "商品編集");
            model.addAttribute("submitLabel", "更新");
            return "products/form";
        }
        try {
            productService.update(id, form);
            return "redirect:/products";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("janCode", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            model.addAttribute("productId", id);
            populateMasterData(model);
            model.addAttribute("formAction", "/products/" + id);
            model.addAttribute("formTitle", "商品編集");
            model.addAttribute("submitLabel", "更新");
            return "products/form";
        }
    }

    @PostMapping("/products/{id}/delete")
    public String delete(@PathVariable Long id) {
        productService.delete(id);
        return "redirect:/products";
    }

    @PostMapping("/products/delete-selected")
    public String deleteSelected(@RequestParam(name = "ids", required = false) java.util.List<Long> ids,
                                 RedirectAttributes redirectAttributes) {
        int deleted = productService.deleteByIds(ids);
        if (deleted == 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "削除対象を選択してください");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "商品を " + deleted + " 件削除しました");
        }
        return "redirect:/products";
    }

    @PostMapping("/products/{id}/discontinue")
    public String discontinue(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            productService.discontinue(id);
            redirectAttributes.addFlashAttribute("successMessage", "商品を取り扱い中止にしました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/products";
    }

    @GetMapping("/products/export")
    public ResponseEntity<byte[]> exportProducts() {
        byte[] body = ("\uFEFF" + productService.exportCsv()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products-export.csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/products/import")
    public String importProducts(@RequestParam("file") MultipartFile file, RedirectAttributes redirectAttributes) {
        try {
            CsvImportResult result = productService.importCsvDetailed(file);
            int count = result.count();
            redirectAttributes.addFlashAttribute("successMessage", "import完了: " + count + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/products";
    }

    private void fillPrimarySupplierValues(ProductForm form) {
        Integer firstPurchase = (form.getSupplierPurchasePrices() != null && !form.getSupplierPurchasePrices().isEmpty())
                ? form.getSupplierPurchasePrices().get(0) : null;
        String firstOrderUnit = (form.getSupplierOrderUnits() != null && !form.getSupplierOrderUnits().isEmpty())
                ? form.getSupplierOrderUnits().get(0) : null;
        Integer firstFactor = (form.getSupplierUnitConversionFactors() != null && !form.getSupplierUnitConversionFactors().isEmpty())
                ? form.getSupplierUnitConversionFactors().get(0) : null;

        if (firstPurchase != null) {
            form.setPurchasePrice(firstPurchase);
        }
        if (firstOrderUnit != null) {
            form.setOrderUnit(firstOrderUnit);
        }
        if (firstFactor != null) {
            form.setUnitConversionFactor(firstFactor);
        }
    }

    private void populateMasterData(Model model) {
        model.addAttribute("categories", categoryRepository.findByDeletedFalseOrderByCategoryNameAsc());
        model.addAttribute("shelves", shelfLocationRepository.findAllByOrderByShelfNameAscShelfNumberAsc());
        model.addAttribute("unitSettings", unitSettingRepository.findByDeletedFalseOrderByUnitNameAsc());
        model.addAttribute("suppliers", supplierRepository.findAll());
    }

    private void ensureSupplierRow(ProductForm form) {
        if (form.getSupplierIds() == null || form.getSupplierIds().isEmpty()) {
            form.getSupplierIds().add(null);
        }
        if (form.getSupplierPurchasePrices() == null || form.getSupplierPurchasePrices().isEmpty()) {
            form.getSupplierPurchasePrices().add(null);
        }
        if (form.getSupplierOrderUnits() == null || form.getSupplierOrderUnits().isEmpty()) {
            form.getSupplierOrderUnits().add("");
        }
        if (form.getSupplierUnitConversionFactors() == null || form.getSupplierUnitConversionFactors().isEmpty()) {
            form.getSupplierUnitConversionFactors().add(null);
        }
    }

    private String normalizeSortBy(String sortBy) {
        if (SORT_BY_PRODUCT_NAME.equals(sortBy)) {
            return SORT_BY_PRODUCT_NAME;
        }
        if (SORT_BY_CURRENT_QTY.equals(sortBy)) {
            return SORT_BY_CURRENT_QTY;
        }
        return SORT_BY_JAN;
    }

    private String normalizeSortDir(String sortDir) {
        return SORT_DIR_DESC.equalsIgnoreCase(sortDir) ? SORT_DIR_DESC : SORT_DIR_ASC;
    }

    private String sortColumnBy(String sortBy) {
        return switch (sortBy) {
            case SORT_BY_PRODUCT_NAME -> "p.product_name";
            case SORT_BY_CURRENT_QTY -> "COALESCE(ib.current_qty, 0)";
            default -> "p.jan_code";
        };
    }

    private String nextSortDir(String currentSortBy, String currentSortDir, String targetSortBy) {
        if (!targetSortBy.equals(currentSortBy)) {
            return SORT_DIR_ASC;
        }
        return SORT_DIR_ASC.equals(currentSortDir) ? SORT_DIR_DESC : SORT_DIR_ASC;
    }

    private @NonNull String safeMessage(Exception ex, @NonNull String fallback) {
        String message = ex.getMessage();
        return message != null ? message : fallback;
    }
}
