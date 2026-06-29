package com.example.IMS.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AppDataLifecycleService {
    private static final Logger log = LoggerFactory.getLogger(AppDataLifecycleService.class);
    private static final List<String> ALL_CSV_TARGETS = List.of(
            "suppliers", "categories", "shelves", "units", "products", "users");

    private final CsvService csvService;

    public AppDataLifecycleService(CsvService csvService) {
        this.csvService = csvService;
    }

    public void importUsersOnStartup() {
        try {
            csvService.importUsersFromDefaultExportFile(true);
            log.info("Startup users import finished from users-export.csv");
        } catch (Exception e) {
            log.warn("Startup users import skipped/failed: {}", e.getMessage());
        }
    }

    public void importAllAfterLogin() {
        try {
            csvService.importFromDefaultExportFiles(ALL_CSV_TARGETS, true);
            log.info("Post-login full CSV import finished");
        } catch (Exception e) {
            log.warn("Post-login full CSV import failed: {}", e.getMessage());
        }
    }

    public void exportAllOnLogout() {
        try {
            csvService.exportByTargets(ALL_CSV_TARGETS);
            log.info("Logout full CSV export finished");
        } catch (Exception e) {
            log.warn("Logout full CSV export failed: {}", e.getMessage());
        }
    }
}
