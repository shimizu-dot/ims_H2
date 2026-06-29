package com.example.IMS.controller;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.example.IMS.form.StockTransactionForm;
import com.example.IMS.repository.SupplierRepository;
import com.example.IMS.service.StockService;

import jakarta.validation.Valid;

@Controller
public class StockController {

    private final StockService stockService;
    private final SupplierRepository supplierRepository;

    public StockController(StockService stockService, SupplierRepository supplierRepository) {
        this.stockService = stockService;
        this.supplierRepository = supplierRepository;
    }

    @GetMapping("/stock")
    public String stockPage(@RequestParam(name = "date", required = false) LocalDate date,
                            @RequestParam(name = "supplierId", required = false) Long supplierId,
                            @RequestParam(name = "mode", required = false, defaultValue = "single") String mode,
                            @RequestParam(name = "historyPage", required = false, defaultValue = "0") int historyPage,
                            @RequestParam(name = "historySize", required = false, defaultValue = "20") int historySize,
                            Model model) {
        StockTransactionForm form = new StockTransactionForm();
        form.setOccurredAt(LocalDate.now());
        form.setMovementType("INBOUND");
        form.setReason("購入");

        LocalDate filterDate = date == null ? LocalDate.now() : date;
        model.addAttribute("stockTransactionForm", form);
        model.addAttribute("historyDate", filterDate);
        model.addAttribute("selectedSupplierId", supplierId);
        model.addAttribute("mode", normalizeMode(mode));
        model.addAttribute("suppliers", supplierRepository.findByDeletedFalseOrderByNameAsc());
        model.addAttribute("supplierProducts", stockService.productsBySupplier(supplierId));
        Page<StockService.StockHistoryRow> historyRows = stockService.historyPageByDate(filterDate, historyPage, historySize);
        model.addAttribute("historyRows", historyRows.getContent());
        model.addAttribute("historyPage", historyRows);
        model.addAttribute("historyPageSize", historySize);
        return "stock/transaction";
    }

    @PostMapping("/stock")
    public String register(@Valid @ModelAttribute("stockTransactionForm") StockTransactionForm form,
                           BindingResult bindingResult,
                           @RequestParam(name = "date", required = false) LocalDate date,
                           @RequestParam(name = "supplierId", required = false) Long supplierId,
                           @RequestParam(name = "mode", required = false, defaultValue = "single") String mode,
                           @RequestParam(name = "historyPage", required = false, defaultValue = "0") int historyPage,
                           @RequestParam(name = "historySize", required = false, defaultValue = "20") int historySize,
                           Model model) {
        LocalDate filterDate = date == null ? LocalDate.now() : date;

        if (bindingResult.hasErrors()) {
            model.addAttribute("historyDate", filterDate);
            model.addAttribute("selectedSupplierId", supplierId);
            model.addAttribute("mode", normalizeMode(mode));
            model.addAttribute("suppliers", supplierRepository.findByDeletedFalseOrderByNameAsc());
            model.addAttribute("supplierProducts", stockService.productsBySupplier(supplierId));
            Page<StockService.StockHistoryRow> historyRows = stockService.historyPageByDate(filterDate, historyPage, historySize);
            model.addAttribute("historyRows", historyRows.getContent());
            model.addAttribute("historyPage", historyRows);
            model.addAttribute("historyPageSize", historySize);
            return "stock/transaction";
        }

        try {
            stockService.registerTransaction(form);
        } catch (IllegalArgumentException ex) {
            bindingResult.reject("stock.invalid", safeMessage(ex, "入力内容を確認してください。"));
            model.addAttribute("historyDate", filterDate);
            model.addAttribute("selectedSupplierId", supplierId);
            model.addAttribute("mode", normalizeMode(mode));
            model.addAttribute("suppliers", supplierRepository.findByDeletedFalseOrderByNameAsc());
            model.addAttribute("supplierProducts", stockService.productsBySupplier(supplierId));
            Page<StockService.StockHistoryRow> historyRows = stockService.historyPageByDate(filterDate, historyPage, historySize);
            model.addAttribute("historyRows", historyRows.getContent());
            model.addAttribute("historyPage", historyRows);
            model.addAttribute("historyPageSize", historySize);
            return "stock/transaction";
        }

        return "redirect:/stock?date=" + form.getOccurredAt() + "&mode=single";
    }

    @PostMapping("/stock/bulk")
    public String registerBulk(@RequestParam("supplierId") Long supplierId,
                               @RequestParam("movementType") String movementType,
                               @RequestParam("occurredAt") LocalDate occurredAt,
                               @RequestParam("reason") String reason,
                               @RequestParam(name = "note", required = false) String note,
                               @RequestParam(name = "productIds", required = false) java.util.List<Long> productIds,
                               @RequestParam Map<String, String> params,
                               @RequestParam(name = "historyPage", required = false, defaultValue = "0") int historyPage,
                               @RequestParam(name = "historySize", required = false, defaultValue = "20") int historySize,
                               Model model) {
        try {
            Map<Long, Integer> quantities = params.entrySet().stream()
                    .filter(e -> e.getKey().startsWith("qty_"))
                    .collect(Collectors.toMap(
                            e -> Long.parseLong(e.getKey().substring(4)),
                            e -> Integer.parseInt(e.getValue().trim().isEmpty() ? "0" : e.getValue().trim())
                    ));
            Map<Long, LocalDate> expiryDates = params.entrySet().stream()
                    .filter(e -> e.getKey().startsWith("expiry_"))
                    .filter(e -> e.getValue() != null && !e.getValue().trim().isEmpty())
                    .collect(Collectors.toMap(
                            e -> Long.parseLong(e.getKey().substring("expiry_".length())),
                            e -> {
                                try {
                                    return LocalDate.parse(e.getValue().trim());
                                } catch (DateTimeParseException ex) {
                                    throw new IllegalArgumentException("有効期限は yyyy/mm/dd 形式で入力してください");
                                }
                            }
                    ));
            stockService.registerBulkBySupplier(supplierId, movementType, occurredAt, reason, note, productIds, quantities, expiryDates);
            return "redirect:/stock?date=" + occurredAt + "&supplierId=" + supplierId + "&mode=bulk";
        } catch (Exception ex) {
            StockTransactionForm form = new StockTransactionForm();
            form.setOccurredAt(occurredAt == null ? LocalDate.now() : occurredAt);
            form.setMovementType("INBOUND");
            form.setReason("購入");
            model.addAttribute("stockTransactionForm", form);
            model.addAttribute("historyDate", occurredAt == null ? LocalDate.now() : occurredAt);
            model.addAttribute("selectedSupplierId", supplierId);
            model.addAttribute("mode", "bulk");
            model.addAttribute("suppliers", supplierRepository.findByDeletedFalseOrderByNameAsc());
            model.addAttribute("supplierProducts", stockService.productsBySupplier(supplierId));
            Page<StockService.StockHistoryRow> historyRows = stockService.historyPageByDate(
                    occurredAt == null ? LocalDate.now() : occurredAt, historyPage, historySize);
            model.addAttribute("historyRows", historyRows.getContent());
            model.addAttribute("historyPage", historyRows);
            model.addAttribute("historyPageSize", historySize);
            model.addAttribute("errorMessage", ex.getMessage());
            return "stock/transaction";
        }
    }

    @PostMapping("/stock/undo")
    public String undo(@RequestParam("movementId") Long movementId,
                       @RequestParam(name = "date", required = false) LocalDate date,
                       @RequestParam(name = "supplierId", required = false) Long supplierId,
                       @RequestParam(name = "mode", required = false, defaultValue = "single") String mode,
                       @RequestParam(name = "historyPage", required = false, defaultValue = "0") int historyPage,
                       @RequestParam(name = "historySize", required = false, defaultValue = "20") int historySize,
                       org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        try {
            stockService.undoTodayMovement(movementId);
            redirectAttributes.addFlashAttribute("successMessage", "UNDOしました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        LocalDate target = date == null ? LocalDate.now() : date;
        String supplierQuery = supplierId == null ? "" : "&supplierId=" + supplierId;
        return "redirect:/stock?date=" + target + supplierQuery + "&mode=" + normalizeMode(mode)
                + "&historyPage=" + historyPage + "&historySize=" + historySize;
    }

    @PostMapping("/stock/history/delete-selected")
    public String deleteSelectedHistory(@RequestParam(name = "ids", required = false) List<Long> ids,
                                        @RequestParam(name = "date", required = false) LocalDate date,
                                        @RequestParam(name = "supplierId", required = false) Long supplierId,
                                        @RequestParam(name = "mode", required = false, defaultValue = "single") String mode,
                                        @RequestParam(name = "historyPage", required = false, defaultValue = "0") int historyPage,
                                        @RequestParam(name = "historySize", required = false, defaultValue = "20") int historySize,
                                        org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        try {
            int deleted = stockService.deleteHistoryMovementsByDate(date, ids);
            redirectAttributes.addFlashAttribute("successMessage", deleted + "件の履歴を削除しました");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        LocalDate target = date == null ? LocalDate.now() : date;
        String supplierQuery = supplierId == null ? "" : "&supplierId=" + supplierId;
        return "redirect:/stock?date=" + target + supplierQuery + "&mode=" + normalizeMode(mode)
                + "&historyPage=" + historyPage + "&historySize=" + historySize;
    }

    @GetMapping("/stock/export/pdf")
    public String exportHistoryPdf(@RequestParam(name = "date", required = false) LocalDate date, Model model) {
        LocalDate target = date == null ? LocalDate.now() : date;
        model.addAttribute("historyDate", target);
        model.addAttribute("historyRows", stockService.historyByDate(target));
        return "stock/history-pdf";
    }

    @GetMapping("/stock/product")
    @ResponseBody
    public ResponseEntity<?> productByJan(@RequestParam("janCode") String janCode) {
        var info = stockService.findProductInfoByJan(janCode);
        if (info == null) {
            return ResponseEntity.ok(Map.of("found", false));
        }
        return ResponseEntity.ok(Map.of(
                "found", true,
                "productId", info.productId(),
                "janCode", info.janCode(),
                "productCode", info.productCode(),
                "productName", info.productName(),
                "currentQty", info.currentQty()));
    }

    @GetMapping("/stock/inbound")
    public String inboundRedirect() {
        return "redirect:/stock";
    }

    @GetMapping("/stock/outbound")
    public String outboundRedirect() {
        return "redirect:/stock";
    }

    private String normalizeMode(String mode) {
        if ("bulk".equalsIgnoreCase(mode)) {
            return "bulk";
        }
        return "single";
    }

    private @NonNull String safeMessage(Exception ex, @NonNull String fallback) {
        String message = ex.getMessage();
        return message != null ? message : fallback;
    }
}
