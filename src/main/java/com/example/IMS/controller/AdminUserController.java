package com.example.IMS.controller;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.form.UserForm;
import com.example.IMS.service.AuthService;
import com.example.IMS.service.UserService;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/admin/users")
    public String list(Model model, HttpSession session) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        if (!model.containsAttribute("userForm")) {
            model.addAttribute("userForm", new UserForm());
        }
        model.addAttribute("users", userService.findAll());
        return "admin/users/list";
    }

    @PostMapping("/admin/users")
    public String create(@Valid @ModelAttribute("userForm") UserForm form,
            BindingResult bindingResult,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        if (bindingResult.hasErrors()) {
            model.addAttribute("users", userService.findAll());
            return "admin/users/list";
        }
        try {
            userService.create(form);
            redirectAttributes.addFlashAttribute("successMessage", "ユーザーを登録しました");
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("userCode", "duplicate", safeMessage(ex, "入力内容を確認してください。"));
            model.addAttribute("users", userService.findAll());
            return "admin/users/list";
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{userId}/toggle")
    public String toggleStatus(@PathVariable Long userId, HttpSession session, RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            userService.toggleActive(userId);
            redirectAttributes.addFlashAttribute("successMessage", "ユーザー状態を更新しました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理に失敗しました。"));
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{userId}/password/reset")
    public String resetPassword(@PathVariable Long userId, HttpSession session, RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            userService.resetPassword(userId);
            redirectAttributes.addFlashAttribute("successMessage", "パスワードを初期化しました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理に失敗しました。"));
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{userId}/password/change")
    public String changePassword(@PathVariable Long userId,
            @RequestParam("newPassword") String newPassword,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            userService.changePassword(userId, newPassword);
            redirectAttributes.addFlashAttribute("successMessage", "パスワードを変更しました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理に失敗しました。"));
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{userId}/delete")
    public String deleteUser(@PathVariable Long userId, HttpSession session, RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            userService.deleteUser(userId);
            redirectAttributes.addFlashAttribute("successMessage", "ユーザーを削除しました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理に失敗しました。"));
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/admin/users/export")
    public ResponseEntity<byte[]> exportUsers(HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(403).build();
        }
        byte[] body = userService.exportUsersCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=users-export.csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/admin/users/import")
    public String importUsers(@RequestParam("file") MultipartFile file,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            int count = userService.importUsersCsv(file);
            redirectAttributes.addFlashAttribute("successMessage", "インポート完了: " + count + "件処理しました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", safeMessage(ex, "処理に失敗しました。"));
        }
        return "redirect:/admin/users";
    }

    private boolean isAdmin(HttpSession session) {
        String role = (String) session.getAttribute(AuthController.SESSION_USER_ROLE);
        String userCode = (String) session.getAttribute(AuthController.SESSION_USER_CODE);
        return AuthService.ROLE_ADMIN.equals(role) && userService.isActiveUser(userCode);
    }

    private @NonNull String safeMessage(IllegalArgumentException ex, @NonNull String fallback) {
        String message = ex.getMessage();
        return message != null ? message : fallback;
    }
}
