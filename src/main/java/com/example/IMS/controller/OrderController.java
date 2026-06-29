package com.example.IMS.controller;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.IMS.service.OrderService;

@Controller
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/orders")
    public String list(Model model) {
        model.addAttribute("orders", orderService.listOrders());
        return "orders/list";
    }

    @GetMapping("/orders/new")
    public String createForm(@RequestParam(name = "supplierId", required = false) Long supplierId,
                             @RequestParam(name = "shortagePage", defaultValue = "0") int shortagePage,
                             @RequestParam(name = "shortageSize", defaultValue = "10") int shortageSize,
                             @RequestParam(name = "otherPage", defaultValue = "0") int otherPage,
                             @RequestParam(name = "otherSize", defaultValue = "10") int otherSize,
                             Model model) {
        populateOrderForm(model, supplierId, LocalDate.now(), shortagePage, shortageSize, otherPage, otherSize);
        return "orders/form";
    }

    @PostMapping("/orders")
    public String create(@RequestParam(name = "supplierId", required = false) Long supplierId,
                         @RequestParam(name = "orderDate", required = false) LocalDate orderDate,
                         @RequestParam(name = "productIds", required = false) List<Long> productIds,
                         @RequestParam(name = "shortagePage", defaultValue = "0") int shortagePage,
                         @RequestParam(name = "shortageSize", defaultValue = "10") int shortageSize,
                         @RequestParam(name = "otherPage", defaultValue = "0") int otherPage,
                         @RequestParam(name = "otherSize", defaultValue = "10") int otherSize,
                         @RequestParam Map<String, String> params,
                         Model model) {
        try {
            Map<Long, Integer> orderQtyByProductId = params.entrySet().stream()
                    .filter(e -> e.getKey().startsWith("orderQty_"))
                    .collect(Collectors.toMap(
                            e -> Long.parseLong(e.getKey().substring("orderQty_".length())),
                            e -> Integer.parseInt(e.getValue().trim().isEmpty() ? "0" : e.getValue().trim())
                    ));
            Long orderId = orderService.createOrderFromSelection(supplierId, orderDate, productIds, orderQtyByProductId);
            return "redirect:/orders/" + orderId + "/pdf";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateOrderForm(model, supplierId, orderDate == null ? LocalDate.now() : orderDate,
                    shortagePage, shortageSize, otherPage, otherSize);
            return "orders/form";
        }
    }

    @PostMapping("/orders/{orderId}/issue")
    public String issue(@PathVariable Long orderId) {
        orderService.issueOrder(orderId);
        return "redirect:/orders";
    }

    @GetMapping("/orders/{orderId}/pdf")
    public String pdf(@PathVariable Long orderId, Model model) {
        model.addAttribute("order", orderService.getOrderPdfView(orderId));
        return "orders/pdf";
    }

    private void populateOrderForm(Model model,
                                   Long supplierId,
                                   LocalDate orderDate,
                                   int shortagePage,
                                   int shortageSize,
                                   int otherPage,
                                   int otherSize) {
        model.addAttribute("orderDate", orderDate);
        model.addAttribute("selectedSupplierId", supplierId);
        model.addAttribute("suppliers", orderService.listSuppliers());

        List<OrderService.ShortageRow> shortageAll = orderService.listShortageProducts(supplierId);
        List<OrderService.ShortageRow> otherAll = orderService.listOtherProducts(supplierId);

        PageSlice<OrderService.ShortageRow> shortageSlice = pageOf(shortageAll, shortagePage, shortageSize);
        PageSlice<OrderService.ShortageRow> otherSlice = pageOf(otherAll, otherPage, otherSize);

        model.addAttribute("shortageRows", shortageSlice.rows());
        model.addAttribute("shortagePage", shortageSlice.page());
        model.addAttribute("shortageSize", shortageSlice.size());
        model.addAttribute("shortageTotalPages", shortageSlice.totalPages());

        model.addAttribute("otherRows", otherSlice.rows());
        model.addAttribute("otherPage", otherSlice.page());
        model.addAttribute("otherSize", otherSlice.size());
        model.addAttribute("otherTotalPages", otherSlice.totalPages());
    }

    private <T> PageSlice<T> pageOf(List<T> rows, int requestedPage, int requestedSize) {
        List<T> safeRows = rows == null ? Collections.emptyList() : rows;
        int size = requestedSize <= 0 ? 10 : Math.min(requestedSize, 100);
        int total = safeRows.size();
        int totalPages = total == 0 ? 1 : (int) Math.ceil((double) total / size);
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int from = page * size;
        int to = Math.min(from + size, total);
        List<T> pageRows = (total == 0 || from >= to) ? Collections.emptyList() : safeRows.subList(from, to);
        return new PageSlice<>(pageRows, page, size, totalPages);
    }

    private record PageSlice<T>(List<T> rows, int page, int size, int totalPages) {
    }
}
