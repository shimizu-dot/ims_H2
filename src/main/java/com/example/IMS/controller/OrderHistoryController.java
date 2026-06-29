package com.example.IMS.controller;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.IMS.service.OrderHistoryService;

@Controller
public class OrderHistoryController {

    private final OrderHistoryService orderHistoryService;

    public OrderHistoryController(OrderHistoryService orderHistoryService) {
        this.orderHistoryService = orderHistoryService;
    }

    @GetMapping("/order-history")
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
            return "order-history/list";
        }

        try {
            model.addAttribute("rows", orderHistoryService.search(effectiveFrom, effectiveTo, keyword));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("rows", java.util.List.of());
        }
        return "order-history/list";
    }
}
