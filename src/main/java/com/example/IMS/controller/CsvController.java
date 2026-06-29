package com.example.IMS.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.service.CsvService;

@Controller
public class CsvController {

    private static final Path DEFAULT_IMPORT_BASE_DIR = Path.of(".");
    private static final Path DEFAULT_IMPORT_SAMPLES_DIR = Path.of("data-samples");

    private final CsvService csvService;

    public CsvController(CsvService csvService) {
        this.csvService = csvService;
    }

    @GetMapping("/csv")
    public String csvPage(Model model) {
        model.addAttribute("masterTargets", masterTargets());
        return "csv/index";
    }

    @PostMapping("/csv/import/products")
    public String importProducts(@RequestParam("file") MultipartFile file,
                                 RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "商品登録のCSVファイルを選択してください。");
            return "redirect:/csv";
        }
        try {
            var result = csvService.importProducts(file);
            redirectAttributes.addFlashAttribute("successMessage", "商品登録のインポートが完了しました: " + result.count() + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (IllegalArgumentException ex) {
            try {
                if (isProductMasterDependencyError(ex)) {
                    List<String> warnings = csvService.importFromDefaultExportFiles(
                            List.of("suppliers", "categories", "shelves", "units"), false);
                    var result = csvService.importProducts(file);
                    redirectAttributes.addFlashAttribute("successMessage", "商品登録のインポートが完了しました: " + result.count() + "件");
                    List<String> allWarnings = new ArrayList<>(warnings);
                    allWarnings.addAll(result.warnings());
                    if (!allWarnings.isEmpty()) {
                        redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", allWarnings));
                    }
                } else {
                    throw ex;
                }
            } catch (Exception retryEx) {
                redirectAttributes.addFlashAttribute("errorMessage", safeMessage(retryEx, "処理中に失敗しました。"));
                return "redirect:/csv";
            }
        }
        return "redirect:/csv";
    }

    @GetMapping("/csv/export/products")
    public String exportProducts() {
        csvService.exportByTargets(List.of("products"));
        return "redirect:/csv";
    }

    @PostMapping("/csv/import/suppliers")
    public String importSuppliers(@RequestParam("file") MultipartFile file,
                                  RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "仕入先登録のCSVファイルを選択してください。");
            return "redirect:/csv";
        }
        try {
            var result = csvService.importSuppliers(file);
            redirectAttributes.addFlashAttribute("successMessage", "仕入先登録のインポートが完了しました: " + result.count() + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    @GetMapping("/csv/export/suppliers")
    public String exportSuppliers() {
        csvService.exportByTargets(List.of("suppliers"));
        return "redirect:/csv";
    }

    @PostMapping("/csv/import/categories")
    public String importCategories(@RequestParam("file") MultipartFile file,
                                   RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "カテゴリ設定のCSVファイルを選択してください。");
            return "redirect:/csv";
        }
        try {
            var result = csvService.importCategories(file);
            redirectAttributes.addFlashAttribute("successMessage", "カテゴリ設定のインポートが完了しました: " + result.count() + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    @GetMapping("/csv/export/categories")
    public String exportCategories() {
        csvService.exportByTargets(List.of("categories"));
        return "redirect:/csv";
    }

    @PostMapping("/csv/import/units")
    public String importUnits(@RequestParam("file") MultipartFile file,
                              RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "単位設定のCSVファイルを選択してください。");
            return "redirect:/csv";
        }
        try {
            var result = csvService.importUnits(file);
            redirectAttributes.addFlashAttribute("successMessage", "単位設定のインポートが完了しました: " + result.count() + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    @GetMapping("/csv/export/units")
    public String exportUnits() {
        csvService.exportByTargets(List.of("units"));
        return "redirect:/csv";
    }

    @PostMapping("/csv/import/users")
    public String importUsers(@RequestParam("file") MultipartFile file,
                              RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "ユーザー登録のCSVファイルを選択してください。");
            return "redirect:/csv";
        }
        try {
            csvService.importUsers(file);
            redirectAttributes.addFlashAttribute("successMessage", "ユーザー登録のインポートが完了しました。");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    @PostMapping("/csv/import/shelves")
    public String importShelves(@RequestParam("file") MultipartFile file,
                                RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "棚番設定のCSVファイルを選択してください。");
            return "redirect:/csv";
        }
        try {
            var result = csvService.importShelves(file);
            redirectAttributes.addFlashAttribute("successMessage", "棚番設定のインポートが完了しました: " + result.count() + "件");
            if (!result.warnings().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", result.warnings()));
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    @GetMapping("/csv/export/shelves")
    public String exportShelves() {
        csvService.exportByTargets(List.of("shelves"));
        return "redirect:/csv";
    }

    @GetMapping("/csv/export/users")
    public String exportUsers() {
        csvService.exportByTargets(List.of("users"));
        return "redirect:/csv";
    }

    @PostMapping("/csv/import/bulk")
    public String importBulk(@RequestParam(name = "targets", required = false) List<String> targets,
                             @RequestParam(name = "file_products", required = false) MultipartFile productsFile,
                             @RequestParam(name = "file_suppliers", required = false) MultipartFile suppliersFile,
                             @RequestParam(name = "file_categories", required = false) MultipartFile categoriesFile,
                             @RequestParam(name = "file_units", required = false) MultipartFile unitsFile,
                             @RequestParam(name = "file_users", required = false) MultipartFile usersFile,
                             @RequestParam(name = "file_shelves", required = false) MultipartFile shelvesFile,
                             @RequestParam(name = "default_file_products", required = false) String productsDefaultFile,
                             @RequestParam(name = "default_file_suppliers", required = false) String suppliersDefaultFile,
                             @RequestParam(name = "default_file_categories", required = false) String categoriesDefaultFile,
                             @RequestParam(name = "default_file_units", required = false) String unitsDefaultFile,
                             @RequestParam(name = "default_file_users", required = false) String usersDefaultFile,
                             @RequestParam(name = "default_file_shelves", required = false) String shelvesDefaultFile,
                             @RequestParam(name = "replaceExisting", required = false, defaultValue = "false") boolean replaceExisting,
                             RedirectAttributes redirectAttributes) {
        List<String> effectiveTargets = expandLinkedTargets(targets);
        if (effectiveTargets.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "対象を1つ以上選択してください。");
            return "redirect:/csv";
        }

        HashMap<String, MultipartFile> fileMap = new HashMap<>();
        fileMap.put("products", resolveImportFile("products", productsFile, productsDefaultFile));
        fileMap.put("suppliers", resolveImportFile("suppliers", suppliersFile, suppliersDefaultFile));
        fileMap.put("categories", resolveImportFile("categories", categoriesFile, categoriesDefaultFile));
        fileMap.put("units", resolveImportFile("units", unitsFile, unitsDefaultFile));
        fileMap.put("users", resolveImportFile("users", usersFile, usersDefaultFile));
        fileMap.put("shelves", resolveImportFile("shelves", shelvesFile, shelvesDefaultFile));

        for (String target : effectiveTargets) {
            MultipartFile targetFile = fileMap.get(target);
            if (targetFile == null || targetFile.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "対象 " + target + " のCSVファイルが見つかりません。ファイルを選択するか、デフォルトファイルを指定してください。");
                return "redirect:/csv";
            }
        }

        boolean hasExistingData = csvService.hasAnyDataByTargets(effectiveTargets);
        if (hasExistingData && !replaceExisting) {
            redirectAttributes.addFlashAttribute("successMessage", "インポートをキャンセルしました。既存データは変更していません。");
            return "redirect:/csv";
        }

        try {
            if (hasExistingData) {
                csvService.clearByTargets(effectiveTargets);
            }
            List<String> warnings = csvService.importByTargets(effectiveTargets, fileMap);
            redirectAttributes.addFlashAttribute("successMessage", "選択したマスタのインポートが完了しました。");
            if (!warnings.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", String.join(" / ", warnings));
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    @PostMapping(value = "/csv/import/has-existing", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public java.util.Map<String, Boolean> hasExistingForImport(
            @RequestParam(name = "targets", required = false) List<String> targets) {
        List<String> effectiveTargets = expandLinkedTargets(targets);
        boolean hasExisting = !effectiveTargets.isEmpty() && csvService.hasAnyDataByTargets(effectiveTargets);
        return java.util.Map.of("hasExisting", hasExisting);
    }

    @PostMapping("/csv/export/bulk")
    public String exportBulk(@RequestParam(name = "targets", required = false) List<String> targets,
                             RedirectAttributes redirectAttributes) {
        List<String> effectiveTargets = expandLinkedTargets(targets);
        if (effectiveTargets.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "対象を1つ以上選択してください。");
            return "redirect:/csv";
        }
        try {
            csvService.exportByTargets(effectiveTargets);
            redirectAttributes.addFlashAttribute("successMessage", "選択したマスタのエクスポートが完了しました。");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理中に失敗しました。"));
        }
        return "redirect:/csv";
    }

    private List<String> expandLinkedTargets(List<String> targets) {
        if (targets == null || targets.isEmpty()) {
            return List.of();
        }
        Set<String> expanded = new LinkedHashSet<>(targets);
        if (expanded.contains("products")) {
            expanded.add("suppliers");
            expanded.add("categories");
            expanded.add("units");
            expanded.add("shelves");
        }
        return new ArrayList<>(expanded);
    }

    private MultipartFile resolveImportFile(String target, MultipartFile uploadFile, String defaultFileName) {
        if (uploadFile != null && !uploadFile.isEmpty()) {
            return uploadFile;
        }
        if (defaultFileName == null || defaultFileName.isBlank()) {
            return null;
        }
        return loadDefaultMultipartFile(target, defaultFileName.trim());
    }

    private MultipartFile loadDefaultMultipartFile(String target, String defaultFileName) {
        Path fromBase = DEFAULT_IMPORT_BASE_DIR.resolve(defaultFileName).normalize();
        if (Files.isRegularFile(fromBase)) {
            return toPathMultipartFile(target, defaultFileName, fromBase);
        }

        Path fromSamples = DEFAULT_IMPORT_SAMPLES_DIR.resolve(defaultFileName).normalize();
        if (Files.isRegularFile(fromSamples)) {
            return toPathMultipartFile(target, defaultFileName, fromSamples);
        }

        return null;
    }

    private MultipartFile toPathMultipartFile(String target, String originalFilename, Path filePath) {
        try {
            byte[] bytes = Files.readAllBytes(filePath);
            return new InMemoryMultipartFile("file_" + target, originalFilename, "text/csv", bytes);
        } catch (IOException e) {
            return null;
        }
    }

    private List<MasterTarget> masterTargets() {
        return List.of(
                new MasterTarget("products", "商品登録", "/products", "/csv/export/products", "/csv/import/products"),
                new MasterTarget("suppliers", "仕入先登録", "/suppliers", "/csv/export/suppliers", "/csv/import/suppliers"),
                new MasterTarget("categories", "カテゴリ設定", "/masters/categories", "/csv/export/categories", "/csv/import/categories"),
                new MasterTarget("units", "単位設定", "/masters/units", "/csv/export/units", "/csv/import/units"),
                new MasterTarget("shelves", "棚番設定", "/masters/shelves", "/csv/export/shelves", "/csv/import/shelves"),
                new MasterTarget("users", "ユーザー登録", "/admin/users", "/csv/export/users", "/csv/import/users")
        );
    }

    private boolean isProductMasterDependencyError(IllegalArgumentException ex) {
        String message = ex.getMessage();
        return message != null && message.startsWith("商品インポートの前に、");
    }

    private @NonNull String safeMessage(Exception ex, @NonNull String fallback) {
        String message = ex.getMessage();
        return message != null ? message : fallback;
    }

    public record MasterTarget(String key, String label, String commandPath, String exportPath, String importPath) {}

    private static class InMemoryMultipartFile implements MultipartFile {
        private final String name;
        private final String originalFilename;
        private final String contentType;
        private final byte[] bytes;

        private InMemoryMultipartFile(String name, String originalFilename, String contentType, byte[] bytes) {
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.bytes = bytes;
        }

        @Override
        public @NonNull String getName() {
            return Objects.requireNonNull(name, "name must not be null");
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return bytes == null || bytes.length == 0;
        }

        @Override
        public long getSize() {
            return bytes.length;
        }

        @Override
        public @NonNull byte[] getBytes() {
            return Objects.requireNonNull(bytes, "bytes must not be null");
        }

        @Override
        public @NonNull java.io.InputStream getInputStream() {
            return new java.io.ByteArrayInputStream(bytes);
        }

        @Override
        public void transferTo(@NonNull java.io.File dest) throws IOException, IllegalStateException {
            Files.write(dest.toPath(), bytes);
        }

        @Override
        public void transferTo(@NonNull Path dest) throws IOException, IllegalStateException {
            Files.write(dest, bytes);
        }
    }
}
