package com.example.IMS.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.example.IMS.form.LoginForm;
import com.example.IMS.service.AppDataLifecycleService;
import com.example.IMS.service.AuthService;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
public class AuthController {
    public static final String SESSION_USER_CODE = "loginUserCode";
    public static final String SESSION_USER_ROLE = "loginUserRole";

    private final AuthService authService;
    private final AppDataLifecycleService appDataLifecycleService;

    public AuthController(AuthService authService, AppDataLifecycleService appDataLifecycleService) {
        this.authService = authService;
        this.appDataLifecycleService = appDataLifecycleService;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/top";
    }

    @GetMapping("/login")
    public String loginPage(Model model) {
        model.addAttribute("loginForm", new LoginForm());
        return "auth/login";
    }

    @PostMapping("/login")
    public String login(@Valid @ModelAttribute("loginForm") LoginForm form, BindingResult bindingResult, HttpSession session) {
        if (bindingResult.hasErrors()) {
            return "auth/login";
        }
        if (authService.isLocked(form.getUserCode())) {
            long remaining = authService.getRemainingLockSeconds(form.getUserCode());
            bindingResult.reject("login.locked",
                    "ログイン失敗が3回続いたためロック中です。約" + (remaining / 60 + 1) + "分後に再試行してください。");
            return "auth/login";
        }
        var role = authService.authenticate(form);
        if (role.isEmpty()) {
            bindingResult.reject("login.failed", "ログインに失敗しました");
            return "auth/login";
        }
        session.setAttribute(SESSION_USER_CODE, form.getUserCode());
        session.setAttribute(SESSION_USER_ROLE, role.get());
        appDataLifecycleService.importAllAfterLogin();
        return "redirect:/dashboard";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        appDataLifecycleService.exportAllOnLogout();
        authService.logout();
        session.invalidate();
        return "redirect:/login";
    }
}
