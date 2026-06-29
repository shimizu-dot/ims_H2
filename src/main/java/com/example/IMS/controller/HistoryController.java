package com.example.IMS.controller;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.IMS.service.HistoryService;

@Controller
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping("/history")
    public String list(@RequestParam(name = "from", required = false) LocalDate from,
                       @RequestParam(name = "to", required = false) LocalDate to,
                       @RequestParam(name = "keyword", required = false) String keyword,
                       @RequestParam(name = "searched", required = false, defaultValue = "false") boolean searched,
                       Model model) {
        LocalDate today = LocalDate.now();
        LocalDate defaultFrom = today.minusDays(30);
        LocalDate effectiveFrom = from == null ? defaultFrom : from;
        LocalDate effectiveTo = to == null ? today : to;

        model.addAttribute("from", effectiveFrom);
        model.addAttribute("to", effectiveTo);
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("searched", searched);
        if (!searched) {
            model.addAttribute("rows", null);
            return "history/list";
        }
        if (keyword == null || keyword.trim().isBlank()) {
            model.addAttribute("errorMessage", "商品指定（JAN or 商品名）は必須です。");
            model.addAttribute("rows", java.util.List.of());
            return "history/list";
        }
        try {
            model.addAttribute("rows", historyService.search(effectiveFrom, effectiveTo, keyword));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("rows", java.util.List.of());
        }
        return "history/list";
    }

    @PostMapping("/history/{actionId}/undo")
    public String undo(@PathVariable Long actionId) {
        historyService.undo(actionId);
        return "redirect:/history";
    }
}
