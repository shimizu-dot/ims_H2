package com.example.IMS.controller;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.entity.Category;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.ShelfLocation;
import com.example.IMS.entity.UnitSetting;
import com.example.IMS.form.CategoryMasterForm;
import com.example.IMS.form.ShelfCreateForm;
import com.example.IMS.form.ShelfSettingForm;
import com.example.IMS.form.UnitSettingForm;
import com.example.IMS.mapper.UnitSettingListMapper;
import com.example.IMS.model.ShelfListRow;
import com.example.IMS.repository.CategoryRepository;
import com.example.IMS.service.CsvImportResult;
import com.example.IMS.service.CategoryService;
import com.example.IMS.service.ProductService;
import com.example.IMS.service.ShelfLocationService;
import com.example.IMS.service.UnitSettingService;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpSession;

@Controller
public class MasterController {
    private static final String EC_CART_SESSION_KEY = "EC_CART";
    private static final String UNIT_SORT_BY_ID = "id";
    private static final String UNIT_SORT_BY_NAME = "unitName";
    private static final String SORT_DIR_ASC = "asc";
    private static final String SORT_DIR_DESC = "desc";

    private final CategoryRepository categoryRepository;
    private final UnitSettingListMapper unitSettingListMapper;
    private final CategoryService categoryService;
    private final ProductService productService;
    private final UnitSettingService unitSettingService;
    private final ShelfLocationService shelfLocationService;

    public MasterController(CategoryRepository categoryRepository,
                            UnitSettingListMapper unitSettingListMapper,
                            CategoryService categoryService,
                            ProductService productService,
                            UnitSettingService unitSettingService,
                            ShelfLocationService shelfLocationService) {
        this.categoryRepository = categoryRepository;
        this.unitSettingListMapper = unitSettingListMapper;
        this.categoryService = categoryService;
        this.productService = productService;
        this.unitSettingService = unitSettingService;
        this.shelfLocationService = shelfLocationService;
    }

    @GetMapping("/masters/categories-tags")
    public String categoriesTags() {
        return "masters/categories-tags";
    }

    @GetMapping("/masters/categories")
    public String categories(Model model) {
        model.addAttribute("categoryForm", new CategoryMasterForm());
        loadCategories(model);
        return "masters/categories";
    }

    @PostMapping("/masters/categories")
    public String createCategory(@Valid @ModelAttribute("categoryForm") CategoryMasterForm form,
                                 BindingResult bindingResult,
                                 Model model) {
        if (bindingResult.hasErrors()) {
            loadCategories(model);
            return "masters/categories";
        }
        try {
            categoryService.create(form.getCategoryName());
            return "redirect:/masters/categories";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("categoryName", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            loadCategories(model);
            return "masters/categories";
        }
    }

    @GetMapping("/masters/categories/{id}/edit")
    public String editCategoryForm(@PathVariable Long id, Model model) {
        Category category = categoryService.findById(id);
        CategoryMasterForm form = new CategoryMasterForm();
        form.setCategoryName(category.getCategoryName());
        model.addAttribute("categoryEditForm", form);
        model.addAttribute("editCategoryId", id);
        model.addAttribute("categoryForm", new CategoryMasterForm());
        loadCategories(model);
        return "masters/categories";
    }

    @PostMapping("/masters/categories/{id}")
    public String updateCategory(@PathVariable Long id,
                                 @Valid @ModelAttribute("categoryEditForm") CategoryMasterForm form,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("editCategoryId", id);
            model.addAttribute("categoryForm", new CategoryMasterForm());
            loadCategories(model);
            return "masters/categories";
        }
        try {
            categoryService.update(id, form.getCategoryName());
            redirectAttributes.addFlashAttribute("successMessage", "カテゴリを更新しました");
            return "redirect:/masters/categories";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("categoryName", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            model.addAttribute("editCategoryId", id);
            model.addAttribute("categoryForm", new CategoryMasterForm());
            loadCategories(model);
            return "masters/categories";
        }
    }

    @PostMapping("/masters/categories/delete-selected")
    public String deleteSelectedCategories(@RequestParam(name = "ids", required = false) java.util.List<Long> ids,
                                           RedirectAttributes redirectAttributes) {
        int deleted = categoryService.deleteByIds(ids);
        if (deleted == 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "削除対象を選択してください");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "カテゴリを" + deleted + "件削除しました");
        }
        return "redirect:/masters/categories";
    }

    @GetMapping("/masters/categories/export")
    public ResponseEntity<byte[]> exportCategories() {
        byte[] body = categoryService.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=categories-export.csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/masters/categories/import")
    public String importCategories(@RequestParam("file") MultipartFile file, RedirectAttributes redirectAttributes) {
        try {
            CsvImportResult result = categoryService.importCsvDetailed(file);
            int count = result.count();
            redirectAttributes.addFlashAttribute("successMessage", "import完了: " + count + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/masters/categories";
    }

    @GetMapping("/masters/units")
    public String units(@RequestParam(name = "sortBy", defaultValue = UNIT_SORT_BY_NAME) String sortBy,
                        @RequestParam(name = "sortDir", defaultValue = SORT_DIR_ASC) String sortDir,
                        Model model) {
        String normalizedSortBy = normalizeUnitSortBy(sortBy);
        String normalizedSortDir = normalizeSortDir(sortDir);
        model.addAttribute("unitSettingForm", new UnitSettingForm());
        loadUnits(model, normalizedSortBy, normalizedSortDir);
        model.addAttribute("sortBy", normalizedSortBy);
        model.addAttribute("sortDir", normalizedSortDir);
        model.addAttribute("idNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, UNIT_SORT_BY_ID));
        model.addAttribute("unitNameNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, UNIT_SORT_BY_NAME));
        return "masters/units";
    }

    @PostMapping("/masters/units")
    public String createUnit(@Valid @ModelAttribute("unitSettingForm") UnitSettingForm form,
                             BindingResult bindingResult,
                             Model model) {
        String sortBy = UNIT_SORT_BY_NAME;
        String sortDir = SORT_DIR_ASC;
        if (bindingResult.hasErrors()) {
            loadUnits(model, sortBy, sortDir);
            model.addAttribute("sortBy", sortBy);
            model.addAttribute("sortDir", sortDir);
            model.addAttribute("idNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_ID));
            model.addAttribute("unitNameNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_NAME));
            return "masters/units";
        }
        try {
            unitSettingService.create(form.getUnitName());
            return "redirect:/masters/units";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("unitName", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            loadUnits(model, sortBy, sortDir);
            model.addAttribute("sortBy", sortBy);
            model.addAttribute("sortDir", sortDir);
            model.addAttribute("idNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_ID));
            model.addAttribute("unitNameNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_NAME));
            return "masters/units";
        }
    }

    @GetMapping("/masters/units/{id}/edit")
    public String editUnitForm(@PathVariable Long id, Model model) {
        UnitSetting unit = unitSettingService.findById(id);
        UnitSettingForm form = new UnitSettingForm();
        form.setUnitName(unit.getUnitName());
        model.addAttribute("unitEditForm", form);
        model.addAttribute("editUnitId", id);
        model.addAttribute("unitSettingForm", new UnitSettingForm());
        String sortBy = UNIT_SORT_BY_NAME;
        String sortDir = SORT_DIR_ASC;
        loadUnits(model, sortBy, sortDir);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("sortDir", sortDir);
        model.addAttribute("idNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_ID));
        model.addAttribute("unitNameNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_NAME));
        return "masters/units";
    }

    @PostMapping("/masters/units/{id}")
    public String updateUnit(@PathVariable Long id,
                             @Valid @ModelAttribute("unitEditForm") UnitSettingForm form,
                             BindingResult bindingResult,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            String sortBy = UNIT_SORT_BY_NAME;
            String sortDir = SORT_DIR_ASC;
            model.addAttribute("editUnitId", id);
            model.addAttribute("unitSettingForm", new UnitSettingForm());
            loadUnits(model, sortBy, sortDir);
            model.addAttribute("sortBy", sortBy);
            model.addAttribute("sortDir", sortDir);
            model.addAttribute("idNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_ID));
            model.addAttribute("unitNameNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_NAME));
            return "masters/units";
        }
        try {
            unitSettingService.update(id, form.getUnitName());
            redirectAttributes.addFlashAttribute("successMessage", "単位を更新しました");
            return "redirect:/masters/units";
        } catch (IllegalArgumentException ex) {
            String sortBy = UNIT_SORT_BY_NAME;
            String sortDir = SORT_DIR_ASC;
            bindingResult.rejectValue("unitName", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            model.addAttribute("editUnitId", id);
            model.addAttribute("unitSettingForm", new UnitSettingForm());
            loadUnits(model, sortBy, sortDir);
            model.addAttribute("sortBy", sortBy);
            model.addAttribute("sortDir", sortDir);
            model.addAttribute("idNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_ID));
            model.addAttribute("unitNameNextDir", nextSortDir(sortBy, sortDir, UNIT_SORT_BY_NAME));
            return "masters/units";
        }
    }

    @PostMapping("/masters/units/delete-selected")
    public String deleteSelectedUnits(@RequestParam(name = "ids", required = false) java.util.List<Long> ids,
                                      RedirectAttributes redirectAttributes) {
        int deleted = unitSettingService.deleteByIds(ids);
        if (deleted == 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "削除対象を選択してください");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "単位を" + deleted + "件削除しました");
        }
        return "redirect:/masters/units";
    }

    @GetMapping("/masters/units/export")
    public ResponseEntity<byte[]> exportUnits() {
        byte[] body = unitSettingService.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=units-export.csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/masters/units/import")
    public String importUnits(@RequestParam("file") MultipartFile file, RedirectAttributes redirectAttributes) {
        try {
            CsvImportResult result = unitSettingService.importCsvDetailed(file);
            int count = result.count();
            redirectAttributes.addFlashAttribute("successMessage", "import完了: " + count + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/masters/units";
    }

    @GetMapping("/masters/shelves")
    public String shelves(@PageableDefault(size = 10) Pageable pageable, Model model) {
        model.addAttribute("shelfCreateForm", new ShelfCreateForm());
        Page<ShelfListRow> page = shelfLocationService.findPage(pageable);
        model.addAttribute("shelves", page.getContent());
        model.addAttribute("page", page);
        return "masters/shelves";
    }

    @PostMapping("/masters/shelves")
    public String createShelves(@Valid @ModelAttribute("shelfCreateForm") ShelfCreateForm form,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            Page<ShelfListRow> page = shelfLocationService.findPage(PageRequest.of(0, 10));
            model.addAttribute("shelves", page.getContent());
            model.addAttribute("page", page);
            return "masters/shelves";
        }
        int created = shelfLocationService.createTenSlots(form.getShelfName());
        redirectAttributes.addFlashAttribute("successMessage", "棚名 " + form.getShelfName().trim() + " の棚番を" + created + "件作成しました");
        return "redirect:/masters/shelves";
    }

    @GetMapping("/masters/shelves/{id}/edit")
    public String editShelfForm(@PathVariable Long id, Model model) {
        ShelfLocation shelf = shelfLocationService.findById(id);
        ShelfSettingForm form = new ShelfSettingForm();
        form.setShelfName(shelf.getShelfName());
        form.setShelfNumber(shelf.getShelfNumber());
        model.addAttribute("shelfEditForm", form);
        model.addAttribute("editShelfId", id);
        model.addAttribute("shelfCreateForm", new ShelfCreateForm());
        Page<ShelfListRow> page = shelfLocationService.findPage(PageRequest.of(0, 10));
        model.addAttribute("shelves", page.getContent());
        model.addAttribute("page", page);
        return "masters/shelves";
    }

    @PostMapping("/masters/shelves/{id}")
    public String updateShelf(@PathVariable Long id,
                              @Valid @ModelAttribute("shelfEditForm") ShelfSettingForm form,
                              BindingResult bindingResult,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("editShelfId", id);
            model.addAttribute("shelfCreateForm", new ShelfCreateForm());
            Page<ShelfListRow> page = shelfLocationService.findPage(PageRequest.of(0, 10));
            model.addAttribute("shelves", page.getContent());
            model.addAttribute("page", page);
            return "masters/shelves";
        }
        try {
            shelfLocationService.update(id, form.getShelfName(), form.getShelfNumber());
            redirectAttributes.addFlashAttribute("successMessage", "棚番を更新しました");
            return "redirect:/masters/shelves";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("editShelfId", id);
            model.addAttribute("shelfCreateForm", new ShelfCreateForm());
            Page<ShelfListRow> page = shelfLocationService.findPage(PageRequest.of(0, 10));
            model.addAttribute("shelves", page.getContent());
            model.addAttribute("page", page);
            model.addAttribute("errorMessage", ex.getMessage());
            return "masters/shelves";
        }
    }

    @PostMapping("/masters/shelves/{id}/delete")
    public String deleteShelf(@PathVariable Long id,
                              RedirectAttributes redirectAttributes) {
        shelfLocationService.delete(id);
        redirectAttributes.addFlashAttribute("successMessage", "棚番を削除しました");
        return "redirect:/masters/shelves";
    }

    @PostMapping("/masters/shelves/delete-selected")
    public String deleteSelectedShelves(@RequestParam(name = "ids", required = false) java.util.List<Long> ids,
                                        RedirectAttributes redirectAttributes) {
        int deleted = shelfLocationService.deleteByIds(ids);
        if (deleted == 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "削除対象を選択してください。");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "棚番を" + deleted + "件削除しました");
        }
        return "redirect:/masters/shelves";
    }

    @GetMapping("/masters/shelves/export")
    public ResponseEntity<byte[]> exportShelves() {
        byte[] body = shelfLocationService.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=shelves-export.csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/masters/shelves/import")
    public String importShelves(@RequestParam("file") MultipartFile file, RedirectAttributes redirectAttributes) {
        try {
            CsvImportResult result = shelfLocationService.importCsvDetailed(file);
            int count = result.count();
            redirectAttributes.addFlashAttribute("successMessage", "import完了: " + count + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/masters/shelves";
    }

    @GetMapping("/ec/settings")
    public String ecSettings(Model model, HttpSession session) {
        model.addAttribute("ecProducts", productService.findEcTargetProducts());
        Map<Long, Integer> cart = getEcCart(session);
        int cartCount = cart.values().stream().mapToInt(Integer::intValue).sum();
        model.addAttribute("ecCartCount", cartCount);
        return "ec/settings";
    }

    @PostMapping("/ec/cart/add")
    public String addEcCart(@RequestParam("productId") Long productId,
                            @RequestParam(name = "qty", defaultValue = "1") Integer qty,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        Product product = productService.findById(productId);
        if (product.isDeleted() || product.isDiscontinued() || !product.isEcCheck()) {
            redirectAttributes.addFlashAttribute("errorMessage", "EC対象外の商品は追加できません");
            return "redirect:/ec/settings";
        }
        int addQty = (qty == null || qty < 1) ? 1 : qty;
        Map<Long, Integer> cart = getEcCart(session);
        cart.merge(productId, addQty, (current, incoming) ->
                (current == null ? 0 : current) + (incoming == null ? 0 : incoming));
        redirectAttributes.addFlashAttribute("successMessage", product.getProductName() + " をカゴに追加しました");
        return "redirect:/ec/settings";
    }

    @PostMapping("/ec/cart/clear")
    public String clearEcCart(HttpSession session, RedirectAttributes redirectAttributes) {
        session.setAttribute(EC_CART_SESSION_KEY, new LinkedHashMap<Long, Integer>());
        redirectAttributes.addFlashAttribute("successMessage", "買い物カゴを空にしました");
        return "redirect:/ec/settings";
    }

    @PostMapping("/ec/purchase")
    public String purchaseEcCart(HttpSession session, RedirectAttributes redirectAttributes) {
        Map<Long, Integer> cart = getEcCart(session);
        if (cart.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "買い物カゴが空です");
            return "redirect:/ec/settings";
        }
        List<String> lines = new ArrayList<>();
        int totalCount = 0;
        for (Map.Entry<Long, Integer> entry : cart.entrySet()) {
            Product product = productService.findById(entry.getKey());
            int qty = entry.getValue() == null ? 0 : entry.getValue();
            if (qty <= 0) {
                continue;
            }
            totalCount += qty;
            lines.add(product.getProductName() + " x " + qty);
        }
        session.setAttribute(EC_CART_SESSION_KEY, new LinkedHashMap<Long, Integer>());
        if (lines.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "有効な購入対象がありません");
        } else {
            redirectAttributes.addFlashAttribute("successMessage",
                    "購入を受け付けました（" + totalCount + "点）: " + String.join(", ", lines));
        }
        return "redirect:/ec/settings";
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Integer> getEcCart(HttpSession session) {
        Object stored = session.getAttribute(EC_CART_SESSION_KEY);
        if (stored instanceof Map<?, ?> map) {
            return (Map<Long, Integer>) map;
        }
        Map<Long, Integer> cart = new LinkedHashMap<>();
        session.setAttribute(EC_CART_SESSION_KEY, cart);
        return cart;
    }

    private void loadCategories(Model model) {
        model.addAttribute("categories", categoryRepository.findByDeletedFalseOrderByCategoryNameAsc());
    }

    private void loadUnits(Model model, String sortBy, String sortDir) {
        model.addAttribute("units", unitSettingListMapper.findAllSorted(
                sortColumnBy(sortBy),
                sortDir.toUpperCase()));
    }

    private String normalizeUnitSortBy(String sortBy) {
        if (UNIT_SORT_BY_ID.equals(sortBy)) {
            return UNIT_SORT_BY_ID;
        }
        return UNIT_SORT_BY_NAME;
    }

    private String normalizeSortDir(String sortDir) {
        return SORT_DIR_DESC.equalsIgnoreCase(sortDir) ? SORT_DIR_DESC : SORT_DIR_ASC;
    }

    private String sortColumnBy(String sortBy) {
        return UNIT_SORT_BY_ID.equals(sortBy) ? "id" : "unit_name";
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
