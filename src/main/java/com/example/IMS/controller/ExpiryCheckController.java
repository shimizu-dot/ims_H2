package com.example.IMS.controller;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.service.ExpiryCheckService;

@Controller
public class ExpiryCheckController {

    private final ExpiryCheckService expiryCheckService;

    public ExpiryCheckController(ExpiryCheckService expiryCheckService) {
        this.expiryCheckService = expiryCheckService;
    }

    @GetMapping("/expiry-check")
    public String list(@RequestParam(name = "from", required = false) LocalDate from,
                       @RequestParam(name = "to", required = false) LocalDate to,
                       @RequestParam(name = "keyword", required = false) String keyword,
                       Model model) {
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        try {
            model.addAttribute("rows", expiryCheckService.listUncheckedRows(from, to, keyword));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("rows", java.util.List.of());
        }
        return "expiry-check/list";
    }

    @PostMapping("/expiry-check/{id}/check")
    public String markChecked(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            expiryCheckService.markChecked(id);
            redirectAttributes.addFlashAttribute("successMessage", "Statusを済に更新しました。");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/expiry-check";
    }
}
