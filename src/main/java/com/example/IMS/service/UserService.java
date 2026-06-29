package com.example.IMS.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.IMS.aop.Auditable;
import com.example.IMS.entity.User;
import com.example.IMS.form.UserForm;
import com.example.IMS.repository.UserRepository;

@Service
public class UserService implements CommandLineRunner {
    private static final String ADMIN_DEFAULT_PASSWORD = "admin0000";
    private static final String USER_DEFAULT_PASSWORD = "user0000";

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    @Transactional
    @Auditable(action = "USER_CREATE", entityType = "users")
    public void create(UserForm form) {
        if (userRepository.existsByUserCode(form.getUserCode())) {
            throw new IllegalArgumentException("既に存在するログインIDです");
        }

        User user = new User();
        user.setUserCode(form.getUserCode());
        user.setUserName(form.getUserCode());
        user.setRole(normalizeRole(form.getRole()));
        user.setPasswordHash(resolvePassword(form.getRole(), form.getPassword()));
        user.setPasswordResetRequired(true);
        user.setActive(true);
        userRepository.save(user);
    }

    @Transactional
    @Auditable(action = "USER_PASSWORD_RESET", entityType = "users")
    public void resetPassword(Long userId) {
        User user = userRepository.findById(Objects.requireNonNull(userId, "userId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("ユーザーが見つかりません"));
        user.setPasswordHash(defaultPasswordByRole(user.getRole()));
        user.setPasswordResetRequired(true);
        userRepository.save(user);
    }

    @Transactional
    @Auditable(action = "USER_PASSWORD_CHANGE", entityType = "users")
    public void changePassword(Long userId, String newPassword) {
        User user = userRepository.findById(Objects.requireNonNull(userId, "userId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("ユーザーが見つかりません"));
        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("パスワードを入力してください");
        }
        user.setPasswordHash(newPassword.trim());
        user.setPasswordResetRequired(false);
        userRepository.save(user);
    }

    @Transactional
    @Auditable(action = "USER_TOGGLE_ACTIVE", entityType = "users")
    public void toggleActive(Long userId) {
        User user = userRepository.findById(Objects.requireNonNull(userId, "userId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("ユーザーが見つかりません"));
        ensureNotSystemUser(user.getUserCode());
        user.setActive(!user.isActive());
        userRepository.save(user);
    }

    @Transactional
    @Auditable(action = "USER_DELETE", entityType = "users")
    public void deleteUser(Long userId) {
        User user = userRepository.findById(Objects.requireNonNull(userId, "userId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("ユーザーが見つかりません"));
        ensureNotSystemUser(user.getUserCode());
        userRepository.delete(user);
    }

    public boolean isActiveUser(String userCode) {
        if (userCode == null || userCode.isBlank()) {
            return false;
        }
        return userRepository.findByUserCode(userCode).map(User::isActive).orElse(false);
    }

    public String exportUsersCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("login_id,role,active,password_reset_required\n");
        for (User user : userRepository.findAll()) {
            sb.append(user.getUserCode()).append(',')
                    .append(user.getRole()).append(',')
                    .append(user.isActive()).append(',')
                    .append(user.isPasswordResetRequired()).append('\n');
        }
        return sb.toString();
    }

    public boolean hasAnyData() {
        return userRepository.count() > 0;
    }

    @Transactional
    public void deleteAllForImport() {
        userRepository.findAll().stream()
                .filter(u -> !isSystemUser(u.getUserCode()))
                .forEach(userRepository::delete);
    }

    @Transactional
    @Auditable(action = "USER_IMPORT", entityType = "users")
    public int importUsersCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("インポートファイルが空です");
        }

        String csv;
        try {
            csv = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("CSVファイルの読み込みに失敗しました");
        }

        int imported = 0;
        try (BufferedReader br = new BufferedReader(new StringReader(csv))) {
            String line;
            int row = 0;
            while ((line = br.readLine()) != null) {
                row++;
                if (line.isBlank()) {
                    continue;
                }
                if (row == 1) {
                    line = stripBom(line);
                }
                if (row == 1 && line.toLowerCase(Locale.ROOT).startsWith("login_id,")) {
                    continue;
                }
                String[] cols = line.split(",", -1);
                if (cols.length < 3) {
                    throw new IllegalArgumentException("CSV形式が不正です: " + row + "行目");
                }

                String userCode = cols[0].trim();
                String role = normalizeRole(cols[1].trim());
                boolean active = Boolean.parseBoolean(cols[2].trim());
                boolean resetRequired = cols.length >= 4 && Boolean.parseBoolean(cols[3].trim());

                if (userCode.isBlank()) {
                    throw new IllegalArgumentException("ログインIDが空です: " + row + "行目");
                }

                userRepository.findByUserCode(userCode).ifPresentOrElse(existing -> {
                    if (isSystemUser(existing.getUserCode())) {
                        return;
                    }
                    existing.setRole(role);
                    existing.setActive(active);
                    existing.setPasswordResetRequired(resetRequired);
                    userRepository.save(existing);
                }, () -> {
                    User user = new User();
                    user.setUserCode(userCode);
                    user.setUserName(userCode);
                    user.setRole(role);
                    user.setActive(active);
                    user.setPasswordResetRequired(resetRequired);
                    user.setPasswordHash(defaultPasswordByRole(role));
                    userRepository.save(user);
                });
                imported++;
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("CSVファイルの読み込みに失敗しました");
        }
        return imported;
    }

    @Override
    @Transactional
    public void run(String... args) {
        ensureDefaultUser("admin", "管理者", AuthService.ROLE_ADMIN);
        ensureDefaultUser("user", "一般ユーザー", AuthService.ROLE_USER);
    }

    private void ensureDefaultUser(String userCode, String userName, String role) {
        if (userRepository.existsByUserCode(userCode)) {
            return;
        }
        User user = new User();
        user.setUserCode(userCode);
        user.setUserName(userName);
        user.setRole(role);
        user.setPasswordHash(defaultPasswordByRole(role));
        user.setPasswordResetRequired(false);
        user.setActive(true);
        userRepository.save(user);
    }

    private String defaultPasswordByRole(String role) {
        return AuthService.ROLE_ADMIN.equals(normalizeRole(role)) ? ADMIN_DEFAULT_PASSWORD : USER_DEFAULT_PASSWORD;
    }

    private String resolvePassword(String role, String inputPassword) {
        if (inputPassword == null || inputPassword.isBlank()) {
            return defaultPasswordByRole(role);
        }
        return inputPassword.trim();
    }

    private String normalizeRole(String role) {
        if (role == null) {
            throw new IllegalArgumentException("権限はADMINまたはUSERを指定してください");
        }
        String normalized = role.trim().toUpperCase(Locale.ROOT);
        if (!AuthService.ROLE_ADMIN.equals(normalized) && !AuthService.ROLE_USER.equals(normalized)) {
            throw new IllegalArgumentException("権限はADMINまたはUSERを指定してください");
        }
        return normalized;
    }

    private void ensureNotSystemUser(String userCode) {
        if (isSystemUser(userCode)) {
            throw new IllegalArgumentException("固定アカウントは変更できません");
        }
    }

    private String stripBom(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
            return line.substring(1);
        }
        return line;
    }

    public boolean isSystemUser(String userCode) {
        return "admin".equalsIgnoreCase(userCode) || "user".equalsIgnoreCase(userCode);
    }
}



