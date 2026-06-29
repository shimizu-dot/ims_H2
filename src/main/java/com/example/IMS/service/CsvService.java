package com.example.IMS.service;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CsvService {
    private static final Path DEFAULT_EXPORT_BASE_DIR = Path.of("data").toAbsolutePath().normalize();
    private static final DateTimeFormatter EXPORT_FILE_SUFFIX_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final ProductService productService;
    private final SupplierService supplierService;
    private final CategoryService categoryService;
    private final UnitSettingService unitSettingService;
    private final UserService userService;
    private final ShelfLocationService shelfLocationService;
    private final DbIdentityResetService dbIdentityResetService;
    private static final List<String> DEFAULT_ALL_TARGETS = List.of(
            "suppliers", "categories", "shelves", "units", "users", "products");

    public CsvService(ProductService productService,
                      SupplierService supplierService,
                      CategoryService categoryService,
                      UnitSettingService unitSettingService,
                      UserService userService,
                      ShelfLocationService shelfLocationService,
                      DbIdentityResetService dbIdentityResetService) {
        this.productService = productService;
        this.supplierService = supplierService;
        this.categoryService = categoryService;
        this.unitSettingService = unitSettingService;
        this.userService = userService;
        this.shelfLocationService = shelfLocationService;
        this.dbIdentityResetService = dbIdentityResetService;
    }

    public CsvImportResult importProducts(MultipartFile file) { return productService.importCsvDetailed(file); }
    public String exportProducts() { return productService.exportCsv(); }

    public CsvImportResult importSuppliers(MultipartFile file) { return supplierService.importCsvDetailed(file); }
    public String exportSuppliers() { return supplierService.exportCsv(); }

    public CsvImportResult importCategories(MultipartFile file) { return categoryService.importCsvDetailed(file); }
    public String exportCategories() { return categoryService.exportCsv(); }

    public CsvImportResult importUnits(MultipartFile file) { return unitSettingService.importCsvDetailed(file); }
    public String exportUnits() { return unitSettingService.exportCsv(); }

    public int importUsers(MultipartFile file) { return userService.importUsersCsv(file); }
    public String exportUsers() { return userService.exportUsersCsv(); }

    public CsvImportResult importShelves(MultipartFile file) { return shelfLocationService.importCsvDetailed(file); }
    public String exportShelves() { return shelfLocationService.exportCsv(); }

    public List<String> importByTargets(List<String> targets, Map<String, MultipartFile> fileMap) {
        List<String> deduplicated = new ArrayList<>(new java.util.LinkedHashSet<>(targets));
        List<String> orderedTargets = new ArrayList<>();
        for (String target : deduplicated) {
            if (!"products".equals(target)) {
                orderedTargets.add(target);
            }
        }
        orderedTargets.sort(Comparator.comparingInt(this::importOrder));
        if (deduplicated.contains("products")) {
            // Always import products last because it depends on other masters.
            orderedTargets.add("products");
        }
        List<String> warnings = new ArrayList<>();
        for (String target : orderedTargets) {
            MultipartFile file = fileMap.get(target);
            switch (target) {
                case "products" -> {
                    CsvImportResult result = importProducts(file);
                    warnings.addAll(result.warnings());
                }
                case "suppliers" -> warnings.addAll(importSuppliers(file).warnings());
                case "categories" -> warnings.addAll(importCategories(file).warnings());
                case "units" -> warnings.addAll(importUnits(file).warnings());
                case "users" -> importUsers(file);
                case "shelves" -> warnings.addAll(importShelves(file).warnings());
                default -> {
                }
            }
        }
        return warnings;
    }

    public List<String> importFromDefaultExportFiles(List<String> targets, boolean replaceExisting) {
        List<String> effectiveTargets = (targets == null || targets.isEmpty()) ? DEFAULT_ALL_TARGETS : targets;
        Map<String, MultipartFile> fileMap = new LinkedHashMap<>();
        List<String> importableTargets = new ArrayList<>();
        for (String target : effectiveTargets) {
            MultipartFile file = loadDefaultExportMultipartFile(target);
            if (file == null || file.isEmpty()) {
                continue;
            }
            fileMap.put(target, file);
            importableTargets.add(target);
        }
        if (importableTargets.isEmpty()) {
            return List.of();
        }
        if (replaceExisting) {
            clearByTargets(importableTargets);
        }
        List<String> warnings = importByTargets(importableTargets, fileMap);
        warnings.forEach(w -> org.slf4j.LoggerFactory.getLogger(CsvService.class).warn("CSV import warning: {}", w));
        return warnings;
    }

    public void importUsersFromDefaultExportFile(boolean replaceExisting) {
        MultipartFile file = loadDefaultExportMultipartFile("users");
        if (file == null || file.isEmpty()) {
            return;
        }
        if (replaceExisting) {
            clearByTargets(List.of("users"));
        }
        importUsers(file);
    }

    private int importOrder(String target) {
        return switch (target) {
            case "suppliers" -> 10;
            case "categories" -> 20;
            case "shelves" -> 30;
            case "units" -> 40;
            case "users" -> 50;
            default -> 100;
        };
    }

    public boolean hasAnyDataByTargets(List<String> targets) {
        for (String target : targets) {
            boolean exists = switch (target) {
                case "products" -> productService.hasAnyData();
                case "suppliers" -> supplierService.hasAnyData();
                case "categories" -> categoryService.hasAnyData();
                case "units" -> unitSettingService.hasAnyData();
                case "users" -> userService.hasAnyData();
                case "shelves" -> shelfLocationService.hasAnyData();
                default -> false;
            };
            if (exists) {
                return true;
            }
        }
        return false;
    }

    public void clearByTargets(List<String> targets) {
        for (String target : targets) {
            switch (target) {
                case "products" -> productService.deleteAllForImport();
                case "suppliers" -> supplierService.deleteAllForImport();
                case "categories" -> categoryService.deleteAllForImport();
                case "units" -> unitSettingService.deleteAllForImport();
                case "users" -> userService.deleteAllForImport();
                case "shelves" -> shelfLocationService.deleteAllForImport();
                default -> {
                }
            }
        }
        dbIdentityResetService.resetForTargets(targets);
    }

    public void exportByTargets(List<String> targets) {
        for (String target : targets) {
            String csv = csvByTarget(target);
            if (csv == null) {
                continue;
            }
            writeCsvFile(filenameByTarget(target), csv);
        }
    }

    private String csvByTarget(String target) {
        return switch (target) {
            case "products" -> exportProducts();
            case "suppliers" -> exportSuppliers();
            case "categories" -> exportCategories();
            case "units" -> exportUnits();
            case "users" -> exportUsers();
            case "shelves" -> exportShelves();
            default -> null;
        };
    }

    private String filenameByTarget(String target) {
        return switch (target) {
            case "products" -> "products-export.csv";
            case "suppliers" -> "suppliers-export.csv";
            case "categories" -> "categories-export.csv";
            case "units" -> "units-export.csv";
            case "users" -> "users-export.csv";
            case "shelves" -> "shelves-export.csv";
            default -> target + "-export.csv";
        };
    }

    private void writeCsvFile(String fileName, String csv) {
        Path outputPath = DEFAULT_EXPORT_BASE_DIR.resolve(fileName).normalize();
        try {
            byte[] bytes = ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8);
            writeOverwrite(outputPath, bytes);
        } catch (IOException e) {
            throw new IllegalArgumentException(
                    "CSVファイルの書き込みに失敗しました: " + outputPath + " / " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void writeOverwrite(Path path, byte[] bytes) throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        try {
            Files.write(path, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (FileSystemException e) {
            Path fallbackPath = fallbackPath(path);
            Files.write(fallbackPath, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        }
    }

    private Path fallbackPath(Path originalPath) {
        String fileName = originalPath.getFileName().toString();
        int extensionIndex = fileName.lastIndexOf('.');
        String base = extensionIndex >= 0 ? fileName.substring(0, extensionIndex) : fileName;
        String ext = extensionIndex >= 0 ? fileName.substring(extensionIndex) : "";
        String suffix = "-" + EXPORT_FILE_SUFFIX_FORMATTER.format(LocalDateTime.now());
        return originalPath.resolveSibling(base + suffix + ext);
    }

    private MultipartFile loadDefaultExportMultipartFile(String target) {
        String fileName = filenameByTarget(target);
        Path inputPath = DEFAULT_EXPORT_BASE_DIR.resolve(fileName).normalize();
        if (!Files.isRegularFile(inputPath)) {
            return null;
        }
        try {
            byte[] bytes = Files.readAllBytes(inputPath);
            return new InMemoryMultipartFile("file_" + target, fileName, "text/csv", bytes);
        } catch (IOException e) {
            return null;
        }
    }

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
