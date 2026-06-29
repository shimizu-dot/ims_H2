package com.example.IMS.service;

import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class H2BackupService {
    private static final String BACKUP_PATH = "./data/tmp/ims-full-export.sql.zip";

    private final JdbcTemplate jdbcTemplate;

    public H2BackupService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String exportFull() {
        ensureBackupDirectory();
        jdbcTemplate.execute("SCRIPT TO '" + BACKUP_PATH + "' COMPRESSION ZIP");
        return BACKUP_PATH;
    }

    public String importFull() {
        ensureBackupDirectory();
        if (!Files.exists(Path.of(BACKUP_PATH))) {
            throw new IllegalArgumentException("バックアップファイルが見つかりません: " + BACKUP_PATH);
        }
        jdbcTemplate.execute("DROP ALL OBJECTS");
        jdbcTemplate.execute("RUNSCRIPT FROM '" + BACKUP_PATH + "' COMPRESSION ZIP");
        return BACKUP_PATH;
    }

    private void ensureBackupDirectory() {
        try {
            Files.createDirectories(Path.of("./data/tmp"));
        } catch (Exception e) {
            throw new IllegalStateException("バックアップ保存先の作成に失敗しました", e);
        }
    }
}
