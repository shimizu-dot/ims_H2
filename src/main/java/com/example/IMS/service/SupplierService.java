package com.example.IMS.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.springframework.boot.CommandLineRunner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.IMS.entity.Supplier;
import com.example.IMS.form.SupplierForm;
import com.example.IMS.mapper.SupplierPagingMapper;
import com.example.IMS.model.SupplierListRow;
import com.example.IMS.repository.SupplierRepository;

@Service
public class SupplierService implements CommandLineRunner {
    private final SupplierRepository supplierRepository;
    private final JdbcTemplate jdbcTemplate;
    private final SupplierPagingMapper supplierPagingMapper;

    public SupplierService(SupplierRepository supplierRepository,
                           JdbcTemplate jdbcTemplate,
                           SupplierPagingMapper supplierPagingMapper) {
        this.supplierRepository = supplierRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.supplierPagingMapper = supplierPagingMapper;
    }

    public Page<SupplierListRow> findPage(Pageable pageable, String sortColumn, String sortDirection) {
        long total = supplierPagingMapper.countAll();
        List<SupplierListRow> rows = supplierPagingMapper.findPage(
                pageable.getPageSize(),
                pageable.getOffset(),
                sortColumn,
                sortDirection);
        List<SupplierListRow> safeRows = rows == null ? Collections.emptyList() : rows;
        return new PageImpl<>(Objects.requireNonNull(safeRows, "rows must not be null"), pageable, total);
    }

    public @NonNull Supplier findById(Long id) {
        return Objects.requireNonNull(
                supplierRepository.findById(Objects.requireNonNull(id, "id must not be null"))
                        .orElseThrow(() -> new IllegalArgumentException("仕入先が見つかりません")),
                "supplier must not be null");
    }

    @Transactional
    public void create(SupplierForm form) {
        if (supplierRepository.existsByName(form.getName().trim())) {
            throw new IllegalArgumentException("既に同名の仕入先が存在します");
        }
        Supplier supplier = new Supplier();
        applyForm(supplier, form);
        supplier.setDeleted(false);
        supplierRepository.save(Objects.requireNonNull(supplier, "supplier must not be null"));
    }

    @Transactional
    public void update(Long id, SupplierForm form) {
        if (supplierRepository.existsByNameAndIdNot(form.getName().trim(), id)) {
            throw new IllegalArgumentException("既に同名の仕入先が存在します");
        }
        Supplier supplier = findById(Objects.requireNonNull(id, "id must not be null"));
        applyForm(supplier, form);
        supplierRepository.save(supplier);
    }

    @Transactional
    public void delete(Long id) {
        supplierRepository.deleteById(Objects.requireNonNull(id, "id must not be null"));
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
            if (supplierRepository.existsById(safeId)) {
                supplierRepository.deleteById(safeId);
                deleted++;
            }
        }
        return deleted;
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("id,name,phone,address,email,contact_person,description\n");
        for (Supplier s : supplierRepository.findAll()) {
            sb.append(s.getId()).append(',')
                    .append(escape(s.getName())).append(',')
                    .append(escape(s.getPhone())).append(',')
                    .append(escape(s.getAddress())).append(',')
                    .append(escape(s.getEmail())).append(',')
                    .append(escape(s.getContactPerson())).append(',')
                    .append(escape(s.getDescription())).append('\n');
        }
        return sb.toString();
    }

    public boolean hasAnyData() {
        return supplierRepository.count() > 0;
    }

    @Transactional
    public void deleteAllForImport() {
        supplierRepository.deleteAll();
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
                    if ("id".equals(firstCol) || "name".equals(firstCol)) {
                        continue;
                    }
                }
                try {
                    String[] cols = line.split(",", -1);
                    if (cols.length < 2) {
                        throw new IllegalArgumentException("CSVの列数が不足しています");
                    }

                    int startIndex = 0;
                    Long supplierId = null;
                    if (cols.length >= 3 && cols[0] != null && cols[0].trim().matches("^\\d+$")) {
                        supplierId = Long.parseLong(cols[0].trim());
                        startIndex = 1;
                    }
                    if (cols.length - startIndex < 2) {
                        throw new IllegalArgumentException("CSVの列数が不足しています");
                    }

                    Supplier supplier = supplierId == null
                            ? new Supplier()
                            : supplierRepository.findById(supplierId).orElseGet(Supplier::new);
                    supplier.setName(value(cols, startIndex));
                    supplier.setPhone(value(cols, startIndex + 1));
                    supplier.setAddress(optionalValue(cols, startIndex + 2));
                    supplier.setEmail(optionalValue(cols, startIndex + 3));
                    supplier.setContactPerson(optionalValue(cols, startIndex + 4));
                    supplier.setDescription(optionalValue(cols, startIndex + 5));
                    supplier.setDeleted(false);
                    if (supplier.getName().isBlank() || supplier.getPhone().isBlank()) {
                        throw new IllegalArgumentException("必須項目（名称・電話番号）が未入力です");
                    }
                    supplierRepository.save(supplier);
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
            jdbcTemplate.execute("ALTER TABLE suppliers DROP COLUMN supplier_code");
        } catch (Exception ignored) {
        }
    }

    private void applyForm(Supplier supplier, SupplierForm form) {
        supplier.setName(form.getName());
        supplier.setDescription(form.getDescription());
        supplier.setAddress(form.getAddress());
        supplier.setPhone(form.getPhone());
        supplier.setEmail(form.getEmail());
        supplier.setContactPerson(form.getContactPerson());
    }

    private String escape(String value) {
        return value == null ? "" : value.replace(",", " ");
    }

    private String value(String[] cols, int index) {
        if (index < 0 || index >= cols.length || cols[index] == null) {
            return "";
        }
        return cols[index].trim();
    }

    private String optionalValue(String[] cols, int index) {
        if (index < 0 || index >= cols.length || cols[index] == null) {
            return null;
        }
        String value = cols[index].trim();
        return value.isEmpty() ? null : value;
    }

    private String safeRowMessage(Exception ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "不明なエラー" : message;
    }
}
