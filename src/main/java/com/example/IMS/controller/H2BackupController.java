package com.example.IMS.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.service.AuthService;
import com.example.IMS.service.H2BackupService;
import com.example.IMS.service.UserService;

import jakarta.servlet.http.HttpSession;

@Controller
public class H2BackupController {
    private final H2BackupService h2BackupService;
    private final UserService userService;

    public H2BackupController(H2BackupService h2BackupService, UserService userService) {
        this.h2BackupService = h2BackupService;
        this.userService = userService;
    }

    @PostMapping("/dashboard/db/export")
    public String exportDb(HttpSession session, RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            String path = h2BackupService.exportFull();
            redirectAttributes.addFlashAttribute("successMessage", "H2全体エクスポート完了: " + path);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "H2全体エクスポート失敗: " + safeMessage(e));
        }
        return "redirect:/dashboard";
    }

    @PostMapping("/dashboard/db/import")
    public String importDb(HttpSession session, RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        try {
            String path = h2BackupService.importFull();
            redirectAttributes.addFlashAttribute("successMessage", "H2全体インポート完了: " + path);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "H2全体インポート失敗: " + safeMessage(e));
        }
        return "redirect:/dashboard";
    }

    private boolean isAdmin(HttpSession session) {
        String userCode = (String) session.getAttribute(AuthController.SESSION_USER_CODE);
        String role = (String) session.getAttribute(AuthController.SESSION_USER_ROLE);
        return userCode != null
                && role != null
                && AuthService.ROLE_ADMIN.equals(role)
                && userService.isActiveUser(userCode);
    }

    private String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
