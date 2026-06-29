package com.example.IMS.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.IMS.repository.CategoryRepository;
import com.example.IMS.repository.ShelfLocationRepository;
import com.example.IMS.service.StocktakeService;
import com.example.IMS.service.StocktakeService.ScopeType;
import com.example.IMS.service.StocktakeService.StocktakeLineRow;

@Controller
public class StocktakeController {

    private final StocktakeService stocktakeService;
    private final CategoryRepository categoryRepository;
    private final ShelfLocationRepository shelfLocationRepository;

    public StocktakeController(StocktakeService stocktakeService,
            CategoryRepository categoryRepository,
            ShelfLocationRepository shelfLocationRepository) {
        this.stocktakeService = stocktakeService;
        this.categoryRepository = categoryRepository;
        this.shelfLocationRepository = shelfLocationRepository;
    }

    @GetMapping("/stocktaking")
    public String stocktakeList(Model model) {
        model.addAttribute("categories", categoryRepository.findByDeletedFalseOrderByCategoryNameAsc());
        model.addAttribute("shelves", shelfLocationRepository.findAllByOrderByShelfNameAscShelfNumberAsc());
        return "stocktake/list";
    }

    @GetMapping("/stocktaking/results")
    public String stocktakeResults(Model model) {
        model.addAttribute("results", stocktakeService.listStocktakes());
        return "stocktake/results-list";
    }

    @PostMapping("/stocktaking/{stocktakeId}/delete")
    public String deleteStocktake(@PathVariable Long stocktakeId, RedirectAttributes redirectAttributes) {
        try {
            stocktakeService.deleteStocktake(stocktakeId);
            redirectAttributes.addFlashAttribute("successMessage", "棚卸結果を削除しました");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/stocktaking/results";
    }

    @GetMapping(value = "/stocktaking/preview", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<StocktakeLineRow> preview(@RequestParam(name = "scopeType", defaultValue = "ALL") String scopeType,
            @RequestParam(name = "categoryIds", required = false) List<Long> categoryIds,
            @RequestParam(name = "shelfIds", required = false) List<Long> shelfIds) {
        ScopeType scope = ScopeType.ALL;
        try {
            scope = ScopeType.valueOf(scopeType.toUpperCase());
        } catch (Exception ignored) {
        }
        return stocktakeService.previewRows(scope, categoryIds, shelfIds);
    }

    @PostMapping("/stocktaking")
    public String createWorksheet(@RequestParam(name = "scopeType") String scopeType,
            @RequestParam(name = "sortBy", required = false, defaultValue = "category") String sortBy,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "categoryIds", required = false) List<Long> categoryIds,
            @RequestParam(name = "shelfId", required = false) Long shelfId,
            @RequestParam(name = "shelfIds", required = false) List<Long> shelfIds,
            @RequestParam(name = "outputType", required = false, defaultValue = "view") String outputType,
            @RequestParam(name = "comment", required = false) String comment,
            RedirectAttributes redirectAttributes) {
        try {
            ScopeType scope = ScopeType.valueOf(scopeType.toUpperCase());
            List<Long> selectedCategoryIds = (categoryIds == null || categoryIds.isEmpty())
                    ? (categoryId == null ? List.of() : List.of(categoryId))
                    : categoryIds;
            List<Long> selectedShelfIds = (shelfIds == null || shelfIds.isEmpty())
                    ? (shelfId == null ? List.of() : List.of(shelfId))
                    : shelfIds;
            Long stocktakeId = stocktakeService.createWorksheet(scope, sortBy, categoryId, selectedCategoryIds, shelfId,
                    selectedShelfIds, comment);
            redirectAttributes.addFlashAttribute("successMessage", "棚卸作業表を作成しました");
            if ("pdf".equalsIgnoreCase(outputType)) {
                return "redirect:/stocktaking/" + stocktakeId + "/print";
            }
            if ("csv".equalsIgnoreCase(outputType)) {
                return "redirect:/stocktaking/" + stocktakeId + "/csv";
            }
            return "redirect:/stocktaking/" + stocktakeId;
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/stocktaking";
        }
    }

    @GetMapping("/stocktaking/{stocktakeId}")
    public String sheet(@PathVariable Long stocktakeId, Model model) {
        model.addAttribute("sheet", stocktakeService.getSheet(stocktakeId));
        return "stocktake/sheet";
    }

    @GetMapping("/stocktaking/{stocktakeId}/print")
    public String sheetPrint(@PathVariable Long stocktakeId, Model model) {
        model.addAttribute("sheet", stocktakeService.getSheet(stocktakeId));
        model.addAttribute("categoryGroups", stocktakeService.getCategoryPrintGroups(stocktakeId));
        return "stocktake/sheet-print";
    }

    @GetMapping("/stocktaking/{stocktakeId}/csv")
    public ResponseEntity<byte[]> sheetCsv(@PathVariable Long stocktakeId) {
        String csv = stocktakeService.exportSheetCsv(stocktakeId);
        byte[] body = ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=stocktake-" + stocktakeId + ".csv")
                .contentType(new MediaType("text", "csv", Objects.requireNonNull(StandardCharsets.UTF_8)))
                .body(body);
    }

    @PostMapping("/stocktaking/{stocktakeId}/import")
    public String importResult(@PathVariable Long stocktakeId,
            @RequestParam("file") MultipartFile file,
            RedirectAttributes redirectAttributes) {
        try {
            int count = stocktakeService.importCountedCsv(stocktakeId, file);
            redirectAttributes.addFlashAttribute("successMessage", "棚卸結果を取り込みました: " + count + "件");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/stocktaking/" + stocktakeId;
    }

    @PostMapping("/stocktaking/{stocktakeId}/finalize")
    public String finalizeStocktake(@PathVariable Long stocktakeId,
            @RequestParam(name = "productIds", required = false) List<Long> productIds,
            @RequestParam(name = "countedQtys", required = false) List<String> countedQtys,
            RedirectAttributes redirectAttributes) {
        try {
            stocktakeService.finalizeStocktake(stocktakeId, productIds, countedQtys);
            redirectAttributes.addFlashAttribute("successMessage", "棚卸結果を保存しました");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/stocktaking/result/" + stocktakeId;
    }

    @GetMapping("/stocktaking/result/{stocktakeId}")
    public String result(@PathVariable Long stocktakeId, Model model) {
        model.addAttribute("result", stocktakeService.getResult(stocktakeId));
        return "stocktake/result";
    }
}
