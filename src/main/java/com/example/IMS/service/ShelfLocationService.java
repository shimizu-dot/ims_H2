package com.example.IMS.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.IMS.entity.ShelfLocation;
import com.example.IMS.mapper.ShelfPagingMapper;
import com.example.IMS.model.ShelfListRow;
import com.example.IMS.repository.ShelfLocationRepository;

@Service
public class ShelfLocationService {
    private final ShelfLocationRepository shelfLocationRepository;
    private final ShelfPagingMapper shelfPagingMapper;

    public ShelfLocationService(ShelfLocationRepository shelfLocationRepository,
                                ShelfPagingMapper shelfPagingMapper) {
        this.shelfLocationRepository = shelfLocationRepository;
        this.shelfPagingMapper = shelfPagingMapper;
    }

    public List<ShelfLocation> findAll() {
        return shelfLocationRepository.findAllByOrderByShelfNameAscShelfNumberAsc();
    }

    public boolean hasAnyData() {
        return shelfLocationRepository.count() > 0;
    }

    @Transactional
    public void deleteAllForImport() {
        shelfLocationRepository.deleteAll();
    }

    public Page<ShelfListRow> findPage(Pageable pageable) {
        long total = shelfPagingMapper.countAll();
        List<ShelfListRow> rows = shelfPagingMapper.findPage(pageable.getPageSize(), pageable.getOffset());
        List<ShelfListRow> safeRows = rows == null ? Collections.emptyList() : rows;
        return new PageImpl<>(Objects.requireNonNull(safeRows, "rows must not be null"), pageable, total);
    }

    @Transactional
    public int createTenSlots(String shelfName) {
        String normalized = normalizeShelfName(shelfName);
        int created = 0;
        for (int no = 1; no <= 10; no++) {
            if (shelfLocationRepository.existsByShelfNameAndShelfNumber(normalized, no)) {
                continue;
            }
            ShelfLocation shelf = new ShelfLocation();
            shelf.setShelfName(normalized);
            shelf.setShelfNumber(no);
            shelfLocationRepository.save(shelf);
            created++;
        }
        return created;
    }

    public ShelfLocation findById(Long id) {
        return shelfLocationRepository.findById(Objects.requireNonNull(id, "id must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("棚番が見つかりません"));
    }

    @Transactional
    public void update(Long id, String shelfName, Integer shelfNumber) {
        ShelfLocation shelf = findById(Objects.requireNonNull(id, "id must not be null"));
        String normalized = normalizeShelfName(shelfName);
        if (shelfLocationRepository.existsByShelfNameAndShelfNumber(normalized, shelfNumber)
                && (!normalized.equals(shelf.getShelfName()) || !shelfNumber.equals(shelf.getShelfNumber()))) {
            throw new IllegalArgumentException("同じ棚名・棚番号は既に登録されています");
        }
        shelf.setShelfName(normalized);
        shelf.setShelfNumber(shelfNumber);
        shelfLocationRepository.save(shelf);
    }

    @Transactional
    public void delete(Long id) {
        shelfLocationRepository.deleteById(Objects.requireNonNull(id, "id must not be null"));
    }

    @Transactional
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        List<Long> uniqueIds = new ArrayList<>();
        for (Long id : ids) {
            if (id != null && !uniqueIds.contains(id)) {
                uniqueIds.add(id);
            }
        }
        for (Long id : uniqueIds) {
            if (shelfLocationRepository.existsById(Objects.requireNonNull(id, "id must not be null"))) {
                shelfLocationRepository.deleteById(Objects.requireNonNull(id, "id must not be null"));
                deleted++;
            }
        }
        return deleted;
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("id,shelf_name,shelf_number\n");
        for (ShelfLocation s : findAll()) {
            sb.append(s.getId()).append(',')
                    .append(s.getShelfName()).append(',')
                    .append(String.format("%02d", s.getShelfNumber())).append('\n');
        }
        return sb.toString();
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
                    if (cols.length < 3) {
                        throw new IllegalArgumentException("CSV形式が不正です");
                    }

                    Long shelfId = null;
                    int startIndex = 0;
                    if (cols.length >= 3 && cols[0] != null && cols[0].trim().matches("^\\d+$")) {
                        shelfId = Long.parseLong(cols[0].trim());
                        startIndex = 1;
                    }

                    String shelfName = normalizeShelfName(value(cols, startIndex));
                    int shelfNumber;
                    try {
                        shelfNumber = Integer.parseInt(value(cols, startIndex + 1));
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("棚番号は数字で入力してください");
                    }
                    if (shelfNumber < 1 || shelfNumber > 99) {
                        throw new IllegalArgumentException("棚番号は1〜99で入力してください");
                    }
                    if (shelfLocationRepository.existsByShelfNameAndShelfNumber(shelfName, shelfNumber)) {
                        continue;
                    }
                    ShelfLocation shelf = shelfId == null
                            ? new ShelfLocation()
                            : shelfLocationRepository.findById(shelfId).orElseGet(ShelfLocation::new);
                    shelf.setShelfName(shelfName);
                    shelf.setShelfNumber(shelfNumber);
                    shelfLocationRepository.save(shelf);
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

    private String normalizeShelfName(String shelfName) {
        if (shelfName == null || shelfName.trim().isEmpty()) {
            throw new IllegalArgumentException("棚名は必須です");
        }
        String normalized = shelfName.trim();
        if (normalized.length() != 1) {
            throw new IllegalArgumentException("棚名は1文字で指定してください");
        }
        return normalized;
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


