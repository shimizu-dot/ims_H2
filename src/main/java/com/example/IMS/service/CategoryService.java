package com.example.IMS.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.IMS.entity.Category;
import com.example.IMS.repository.CategoryRepository;

@Service
public class CategoryService implements CommandLineRunner {
    private final CategoryRepository categoryRepository;
    private final JdbcTemplate jdbcTemplate;

    public CategoryService(CategoryRepository categoryRepository, JdbcTemplate jdbcTemplate) {
        this.categoryRepository = categoryRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("id,category_name\n");
        for (Category c : categoryRepository.findByDeletedFalseOrderByCategoryNameAsc()) {
            sb.append(c.getId()).append(',').append(c.getCategoryName()).append('\n');
        }
        return sb.toString();
    }

    public boolean hasAnyData() {
        return categoryRepository.count() > 0;
    }

    @Transactional
    public void deleteAllForImport() {
        categoryRepository.deleteAll();
    }

    @Transactional
    public void create(String categoryName) {
        String normalized = categoryName == null ? "" : categoryName.trim();
        if (categoryRepository.existsByCategoryNameAndDeletedFalse(normalized)) {
            throw new IllegalArgumentException("既に同名のカテゴリが存在します");
        }
        Category c = new Category();
        c.setCategoryName(normalized);
        c.setDeleted(false);
        categoryRepository.save(c);
    }

    public Category findById(Long id) {
        return categoryRepository.findById(Objects.requireNonNull(id, "id must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("カテゴリが見つかりません"));
    }

    @Transactional
    public void update(Long id, String categoryName) {
        String normalized = categoryName == null ? "" : categoryName.trim();
        if (categoryRepository.existsByCategoryNameAndDeletedFalseAndIdNot(normalized, id)) {
            throw new IllegalArgumentException("既に同名のカテゴリが存在します");
        }
        Category c = findById(Objects.requireNonNull(id, "id must not be null"));
        c.setCategoryName(normalized);
        categoryRepository.save(c);
    }

    @Transactional
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            Long safeId = Objects.requireNonNull(id, "id must not be null");
            if (categoryRepository.existsById(safeId)) {
                categoryRepository.deleteById(safeId);
                deleted++;
            }
        }
        return deleted;
    }

    @Transactional
    public int importCsv(MultipartFile file) {
        return importCsvDetailed(file).count();
    }

    @Transactional
    public CsvImportResult importCsvDetailed(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("インポートファイルが空です");
        }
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
            while ((line = br.readLine()) != null) {
                row++;
                if (row == 1 && line != null && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1);
                }
                if (line.isBlank()) {
                    continue;
                }
                if (row == 1) {
                    String firstCol = line.split(",", -1)[0].trim().toLowerCase();
                    if ("id".equals(firstCol)) {
                        continue;
                    }
                }
                try {
                    String[] cols = line.split(",", -1);

                    Long categoryId = null;
                    String name;
                    if (cols.length >= 2 && cols[0] != null && cols[0].trim().matches("^\\d+$")) {
                        categoryId = Long.parseLong(cols[0].trim());
                        name = value(cols, 1);
                    } else {
                        name = value(cols, 0);
                    }

                    if (name.isBlank()) {
                        throw new IllegalArgumentException("カテゴリ名が空です");
                    }
                    Category c = categoryId == null
                            ? new Category()
                            : categoryRepository.findById(categoryId).orElseGet(Category::new);
                    c.setCategoryName(name);
                    c.setDeleted(false);
                    categoryRepository.save(c);
                    count++;
                } catch (Exception rowEx) {
                    warnings.add(row + "行目: " + safeRowMessage(rowEx));
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("CSVファイルの読み込みに失敗しました");
        }
        return new CsvImportResult(count, warnings);
    }

    @Override
    public void run(String... args) {
        try {
            jdbcTemplate.execute("ALTER TABLE categories DROP COLUMN category_code");
        } catch (Exception ignored) {
        }
    }

    private String value(String[] cols, int index) {
        if (index < 0 || index >= cols.length || cols[index] == null) {
            return "";
        }
        return cols[index].trim();
    }

    private String safeRowMessage(Exception ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "不明なエラー" : message;
    }
}
