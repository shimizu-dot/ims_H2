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

import com.example.IMS.entity.UnitSetting;
import com.example.IMS.repository.UnitSettingRepository;

@Service
public class UnitSettingService implements CommandLineRunner {
    private final UnitSettingRepository unitSettingRepository;
    private final JdbcTemplate jdbcTemplate;

    public UnitSettingService(UnitSettingRepository unitSettingRepository, JdbcTemplate jdbcTemplate) {
        this.unitSettingRepository = unitSettingRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("id,unit_name\n");
        for (UnitSetting u : unitSettingRepository.findByDeletedFalseOrderByUnitNameAsc()) {
            sb.append(u.getId()).append(',').append(u.getUnitName()).append('\n');
        }
        return sb.toString();
    }

    public boolean hasAnyData() {
        return unitSettingRepository.count() > 0;
    }

    @Transactional
    public void deleteAllForImport() {
        unitSettingRepository.deleteAll();
    }

    @Transactional
    public void create(String unitName) {
        String normalized = unitName == null ? "" : unitName.trim();
        if (unitSettingRepository.existsByUnitNameAndDeletedFalse(normalized)) {
            throw new IllegalArgumentException("既に登録済みの単位名です");
        }
        UnitSetting u = new UnitSetting();
        u.setUnitName(normalized);
        u.setDeleted(false);
        unitSettingRepository.save(u);
    }

    public UnitSetting findById(Long id) {
        return unitSettingRepository.findById(Objects.requireNonNull(id, "id must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("単位が見つかりません"));
    }

    @Transactional
    public void update(Long id, String unitName) {
        String normalized = unitName == null ? "" : unitName.trim();
        if (unitSettingRepository.existsByUnitNameAndDeletedFalseAndIdNot(normalized, id)) {
            throw new IllegalArgumentException("既に登録済みの単位名です");
        }
        UnitSetting u = findById(Objects.requireNonNull(id, "id must not be null"));
        u.setUnitName(normalized);
        unitSettingRepository.save(u);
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
            if (unitSettingRepository.existsById(safeId)) {
                unitSettingRepository.deleteById(safeId);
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
                    String name = cols.length >= 2 ? value(cols, 1) : value(cols, 0);
                    if (name.isBlank()) {
                        throw new IllegalArgumentException("単位名が空です");
                    }
                    UnitSetting u = new UnitSetting();
                    u.setUnitName(name);
                    u.setDeleted(false);
                    unitSettingRepository.save(u);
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
            jdbcTemplate.execute("ALTER TABLE unit_settings DROP COLUMN unit_code");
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

