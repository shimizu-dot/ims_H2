package com.example.IMS.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.IMS.service.AuthService;
import com.example.IMS.service.UserService;

import jakarta.servlet.http.HttpSession;

@Controller
public class DashboardController {
    private final UserService userService;

    public DashboardController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, HttpSession session) {
        String userCode = (String) session.getAttribute(AuthController.SESSION_USER_CODE);
        String role = (String) session.getAttribute(AuthController.SESSION_USER_ROLE);
        if (userCode == null || role == null || !userService.isActiveUser(userCode)) {
            session.invalidate();
            return "redirect:/login";
        }

        List<CommandItem> userCommands = List.of(
                new CommandItem("入出庫登録", "/stock"),
                new CommandItem("発注書作成", "/orders/new"),
                new CommandItem("棚卸", "/stocktaking"),
                new CommandItem("商品履歴", "/history"),
                new CommandItem("発注履歴", "/order-history"),
                new CommandItem("期限チェック", "/expiry-check"));

        List<CommandItem> adminCommands = AuthService.ROLE_ADMIN.equals(role)
                ? List.of(
                        new CommandItem("商品登録", "/products"),
                        new CommandItem("仕入先登録", "/suppliers"),
                        new CommandItem("カテゴリ設定", "/masters/categories"),
                        new CommandItem("単位設定", "/masters/units"),
                        new CommandItem("棚番設定", "/masters/shelves"),
                        new CommandItem("ECサイト", "/ec/settings"),
                        new CommandItem("ユーザー管理", "/admin/users"),
                        new CommandItem("CSV入出力", "/csv"),
                        new CommandItem("監査ログ", "/admin/audit-logs"))
                : List.of();

        model.addAttribute("userCode", userCode);
        model.addAttribute("role", role);
        model.addAttribute("userCommands", userCommands);
        model.addAttribute("adminCommands", adminCommands);
        return "common/dashboard";
    }

    public record CommandItem(String label, String path) {
    }
}
