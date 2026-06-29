package com.example.IMS.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.entity.AuditLog;
import com.example.IMS.service.AuditLogService;
import com.example.IMS.service.AuthService;
import com.example.IMS.service.UserService;

import jakarta.servlet.http.HttpSession;

@Controller
public class AuditLogController {
    private final AuditLogService auditLogService;
    private final UserService userService;

    public AuditLogController(AuditLogService auditLogService, UserService userService) {
        this.auditLogService = auditLogService;
        this.userService = userService;
    }

    @GetMapping("/admin/audit-logs")
    public String list(@RequestParam(name = "dateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                       @RequestParam(name = "dateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                       @RequestParam(name = "action", required = false) String action,
                       @RequestParam(name = "entityType", required = false) String entityType,
                       @RequestParam(name = "userId", required = false) String userId,
                       @PageableDefault(size = 50) Pageable pageable,
                       HttpSession session,
                       Model model) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }
        Page<AuditLog> page = auditLogService.searchAuditLogs(dateFrom, dateTo, action, entityType, userId, pageable);
        model.addAttribute("logs", page.getContent());
        model.addAttribute("page", page);
        model.addAttribute("dateFrom", dateFrom);
        model.addAttribute("dateTo", dateTo);
        model.addAttribute("action", action);
        model.addAttribute("entityType", entityType);
        model.addAttribute("userId", userId);
        return "admin/audit-logs/list";
    }

    @PostMapping("/admin/audit-logs/delete-selected")
    public String deleteSelected(@RequestParam(name = "ids", required = false) List<Long> ids,
                                 @RequestParam(name = "dateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                 @RequestParam(name = "dateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                 @RequestParam(name = "action", required = false) String action,
                                 @RequestParam(name = "entityType", required = false) String entityType,
                                 @RequestParam(name = "userId", required = false) String userId,
                                 @RequestParam(name = "page", required = false, defaultValue = "0") int page,
                                 @RequestParam(name = "size", required = false, defaultValue = "50") int size,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        if (!isAdmin(session)) {
            return "redirect:/dashboard";
        }

        int deleted = auditLogService.deleteByIds(ids);
        if (deleted == 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "削除対象を選択してください");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "監査ログを " + deleted + " 件削除しました");
        }

        redirectAttributes.addAttribute("dateFrom", dateFrom);
        redirectAttributes.addAttribute("dateTo", dateTo);
        redirectAttributes.addAttribute("action", action);
        redirectAttributes.addAttribute("entityType", entityType);
        redirectAttributes.addAttribute("userId", userId);
        redirectAttributes.addAttribute("page", Math.max(page, 0));
        redirectAttributes.addAttribute("size", Math.max(size, 1));
        return "redirect:/admin/audit-logs";
    }

    private boolean isAdmin(HttpSession session) {
        String role = (String) session.getAttribute(AuthController.SESSION_USER_ROLE);
        String userCode = (String) session.getAttribute(AuthController.SESSION_USER_CODE);
        return AuthService.ROLE_ADMIN.equals(role) && userService.isActiveUser(userCode);
    }
}
