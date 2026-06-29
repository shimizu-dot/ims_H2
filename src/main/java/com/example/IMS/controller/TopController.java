package com.example.IMS.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpSession;

@Controller
public class TopController {

    @GetMapping("/top")
    public String top(HttpSession session) {
        String userCode = (String) session.getAttribute(AuthController.SESSION_USER_CODE);
        String role = (String) session.getAttribute(AuthController.SESSION_USER_ROLE);
        if (userCode == null || role == null) {
            return "redirect:/login";
        }
        return "redirect:/dashboard";
    }
}
