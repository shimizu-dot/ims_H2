package com.example.IMS.config;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.example.IMS.entity.User;
import com.example.IMS.service.AuthService;
import com.example.IMS.service.AppDataLifecycleService;
import com.example.IMS.repository.UserRepository;

import jakarta.annotation.PreDestroy;

@Component
public class H2SnapshotManager {
    private static final Logger log = LoggerFactory.getLogger(H2SnapshotManager.class);
    private static final Path LEGACY_SNAPSHOT_PATH = Paths.get("./data/h2-backup.sql").toAbsolutePath().normalize();

    private final JdbcTemplate jdbcTemplate;
    private final Path snapshotPath;
    private final UserRepository userRepository;
    private final AppDataLifecycleService appDataLifecycleService;

    public H2SnapshotManager(JdbcTemplate jdbcTemplate,
                             UserRepository userRepository,
                             AppDataLifecycleService appDataLifecycleService,
                             @Value("${app.h2.snapshot.path:./data/h2-backup.sql}") String snapshotPath) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.appDataLifecycleService = appDataLifecycleService;
        this.snapshotPath = Paths.get(Objects.requireNonNull(snapshotPath, "snapshotPath must not be null"))
                .toAbsolutePath()
                .normalize();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restoreOnStartup() {
        Path restoreSource = Files.exists(snapshotPath) ? snapshotPath : LEGACY_SNAPSHOT_PATH;
        if (!Files.exists(restoreSource)) {
            log.info("H2 snapshot not found. Skip restore: {}", snapshotPath);
            appDataLifecycleService.importUsersOnStartup();
            return;
        }
        try {
            jdbcTemplate.execute("DROP ALL OBJECTS");
            jdbcTemplate.execute("RUNSCRIPT FROM '" + toH2Path(restoreSource) + "' CHARSET 'UTF-8'");
            ensureDefaultUsers();
            appDataLifecycleService.importUsersOnStartup();
            log.info("H2 snapshot restored: {}", restoreSource);
        } catch (Exception e) {
            log.error("Failed to restore H2 snapshot: {}", restoreSource, e);
        }
    }

    @PreDestroy
    public void backupOnShutdown() {
        try {
            if (snapshotPath.getParent() != null) {
                Files.createDirectories(snapshotPath.getParent());
            }
            jdbcTemplate.execute("SCRIPT TO '" + toH2Path(snapshotPath) + "' CHARSET 'UTF-8'");
            log.info("H2 snapshot exported: {}", snapshotPath);
        } catch (IOException e) {
            log.error("Failed to prepare snapshot directory: {}", snapshotPath, e);
        } catch (Exception e) {
            log.error("Failed to export H2 snapshot: {}", snapshotPath, e);
        }
    }

    private String toH2Path(Path path) {
        return path.toString().replace("\\", "/").replace("'", "''");
    }

    private void ensureDefaultUsers() {
        createIfMissing("admin", "管理者", AuthService.ROLE_ADMIN, "admin0000");
        createIfMissing("user", "一般ユーザー", AuthService.ROLE_USER, "user0000");
    }

    private void createIfMissing(String userCode, String userName, String role, String password) {
        if (userRepository.existsByUserCode(userCode)) {
            return;
        }
        User user = new User();
        user.setUserCode(userCode);
        user.setUserName(userName);
        user.setRole(role);
        user.setPasswordHash(password);
        user.setPasswordResetRequired(false);
        user.setActive(true);
        userRepository.save(user);
    }
}
