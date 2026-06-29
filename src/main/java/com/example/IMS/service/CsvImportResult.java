package com.example.IMS.service;

import java.util.List;

public record CsvImportResult(int count, List<String> warnings) {
    public CsvImportResult {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }
}
