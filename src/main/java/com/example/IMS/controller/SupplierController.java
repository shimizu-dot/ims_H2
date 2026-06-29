package com.example.IMS.controller;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.data.domain.Page;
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

import com.example.IMS.form.SupplierForm;
import com.example.IMS.model.SupplierListRow;
import com.example.IMS.service.CsvImportResult;
import com.example.IMS.service.SupplierService;

import jakarta.validation.Valid;

@Controller
public class SupplierController {
    private static final String SORT_BY_ID = "id";
    private static final String SORT_BY_NAME = "name";
    private static final String SORT_DIR_ASC = "asc";
    private static final String SORT_DIR_DESC = "desc";

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping("/suppliers")
    public String list(@PageableDefault(size = 10) Pageable pageable,
                       @RequestParam(name = "sortBy", required = false, defaultValue = SORT_BY_ID) String sortBy,
                       @RequestParam(name = "sortDir", required = false, defaultValue = SORT_DIR_DESC) String sortDir,
                       Model model) {
        String normalizedSortBy = normalizeSortBy(sortBy);
        String normalizedSortDir = normalizeSortDir(sortDir);
        Page<SupplierListRow> page = supplierService.findPage(
                pageable,
                sortColumnBy(normalizedSortBy),
                normalizedSortDir.toUpperCase());
        model.addAttribute("suppliers", page.getContent());
        model.addAttribute("page", page);
        model.addAttribute("sortBy", normalizedSortBy);
        model.addAttribute("sortDir", normalizedSortDir);
        model.addAttribute("idNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, SORT_BY_ID));
        model.addAttribute("nameNextDir", nextSortDir(normalizedSortBy, normalizedSortDir, SORT_BY_NAME));
        return "suppliers/list";
    }

    @GetMapping("/suppliers/new")
    public String createForm(Model model) {
        model.addAttribute("supplierForm", new SupplierForm());
        return "suppliers/form";
    }

    @PostMapping("/suppliers")
    public String create(@Valid @ModelAttribute("supplierForm") SupplierForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (bindingResult.hasErrors()) {
            return "suppliers/form";
        }
        try {
            supplierService.create(form);
            return "redirect:/suppliers";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("name", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            return "suppliers/form";
        }
    }

    @GetMapping("/suppliers/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        var supplier = supplierService.findById(id);
        SupplierForm form = new SupplierForm();
        form.setName(supplier.getName());
        form.setDescription(supplier.getDescription());
        form.setAddress(supplier.getAddress());
        form.setPhone(supplier.getPhone());
        form.setEmail(supplier.getEmail());
        form.setContactPerson(supplier.getContactPerson());
        model.addAttribute("supplierForm", form);
        model.addAttribute("supplierId", id);
        return "suppliers/edit";
    }

    @PostMapping("/suppliers/{id}")
    public String update(@PathVariable Long id,
            @Valid @ModelAttribute("supplierForm") SupplierForm form,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("supplierId", id);
            return "suppliers/edit";
        }
        try {
            supplierService.update(id, form);
            return "redirect:/suppliers";
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("name", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            model.addAttribute("supplierId", id);
            return "suppliers/edit";
        }
    }

    @PostMapping("/suppliers/{id}/delete")
    public String delete(@PathVariable Long id) {
        supplierService.delete(id);
        return "redirect:/suppliers";
    }

    @PostMapping("/suppliers/delete-selected")
    public String deleteSelected(@RequestParam(name = "ids", required = false) java.util.List<Long> ids,
                                 RedirectAttributes redirectAttributes) {
        int deleted = supplierService.deleteByIds(ids);
        if (deleted == 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "削除対象を選択してください");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "取引先を" + deleted + "件削除しました");
        }
        return "redirect:/suppliers";
    }

    @GetMapping("/suppliers/export")
    public ResponseEntity<byte[]> exportSuppliers() {
        byte[] body = supplierService.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=suppliers-export.csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/suppliers/import")
    public String importSuppliers(@RequestParam("file") MultipartFile file, RedirectAttributes redirectAttributes) {
        try {
            CsvImportResult result = supplierService.importCsvDetailed(file);
            int count = result.count();
            redirectAttributes.addFlashAttribute("successMessage", "import完了: " + count + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/suppliers";
    }

    private String normalizeSortBy(String sortBy) {
        return SORT_BY_NAME.equals(sortBy) ? SORT_BY_NAME : SORT_BY_ID;
    }

    private String normalizeSortDir(String sortDir) {
        return SORT_DIR_ASC.equalsIgnoreCase(sortDir) ? SORT_DIR_ASC : SORT_DIR_DESC;
    }

    private String sortColumnBy(String sortBy) {
        return SORT_BY_NAME.equals(sortBy) ? "name" : "id";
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
