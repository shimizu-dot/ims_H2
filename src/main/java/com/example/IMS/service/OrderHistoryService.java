package com.example.IMS.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.OrderHeader;
import com.example.IMS.entity.OrderLine;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.Supplier;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.OrderHeaderRepository;
import com.example.IMS.repository.OrderLineRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.SupplierRepository;

@Service
public class OrderHistoryService {

    private final OrderHeaderRepository orderHeaderRepository;
    private final OrderLineRepository orderLineRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;

    public OrderHistoryService(OrderHeaderRepository orderHeaderRepository,
                               OrderLineRepository orderLineRepository,
                               ProductRepository productRepository,
                               SupplierRepository supplierRepository,
                               InventoryBalanceRepository inventoryBalanceRepository) {
        this.orderHeaderRepository = orderHeaderRepository;
        this.orderLineRepository = orderLineRepository;
        this.productRepository = productRepository;
        this.supplierRepository = supplierRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
    }

    public List<ProductOrderHistoryView> search(LocalDate fromDate, LocalDate toDate, String keyword) {
        if (fromDate == null || toDate == null) {
            return List.of();
        }
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("終了日は開始日以降を指定してください");
        }

        String key = keyword == null ? "" : keyword.trim().toLowerCase();
        Map<Long, Product> productMap = new HashMap<>();
        for (Product p : productRepository.findAll()) {
            if (!p.isDeleted()) {
                productMap.put(p.getId(), p);
            }
        }

        List<OrderHeader> issuedOrders = orderHeaderRepository.findAll().stream()
                .filter(o -> "ISSUED".equals(o.getStatus()))
                .filter(o -> !o.getOrderDate().isBefore(fromDate) && !o.getOrderDate().isAfter(toDate))
                .toList();

        if (issuedOrders.isEmpty()) {
            return List.of();
        }

        Map<Long, Supplier> supplierMap = new HashMap<>();
        for (Supplier s : supplierRepository.findAll()) {
            supplierMap.put(s.getId(), s);
        }

        Map<Long, List<OrderLine>> linesByOrderId = new HashMap<>();
        for (OrderHeader header : issuedOrders) {
            linesByOrderId.put(header.getId(), orderLineRepository.findByOrderIdOrderByIdAsc(header.getId()));
        }

        Map<Long, ProductOrderHistoryView> byProductId = new HashMap<>();

        for (OrderHeader header : issuedOrders) {
            Supplier supplier = supplierMap.get(header.getSupplierId());
            String supplierName = supplier == null ? "-" : supplier.getName();
            String supplierNameLower = supplierName.toLowerCase();
            for (OrderLine line : linesByOrderId.getOrDefault(header.getId(), List.of())) {
                Product product = productMap.get(line.getProductId());
                if (product == null) {
                    continue;
                }
                boolean productMatch = (product.getJanCode() != null && product.getJanCode().contains(key))
                        || (product.getProductName() != null && product.getProductName().toLowerCase().contains(key));
                boolean supplierMatch = supplierNameLower.contains(key);
                if (!key.isEmpty() && !productMatch && !supplierMatch) {
                    continue;
                }

                ProductOrderHistoryView view = byProductId.computeIfAbsent(product.getId(), id -> {
                    int currentQty = inventoryBalanceRepository.findByProductId(product.getId())
                            .map(InventoryBalance::getCurrentQty)
                            .orElse(0);
                    return new ProductOrderHistoryView(
                            product.getId(),
                            product.getJanCode(),
                            product.getProductName(),
                            product.getSpec(),
                            product.getBaseStockQty(),
                            currentQty,
                            new ArrayList<>());
                });
                view.histories().add(new OrderHistoryRow(
                        header.getOrderDate(),
                        supplierName,
                        line.getOrderQtyBox(),
                        header.getRemarks()
                ));
            }
        }

        return byProductId.values().stream()
                .filter(v -> !v.histories().isEmpty())
                .peek(v -> v.histories().sort(Comparator.comparing(OrderHistoryRow::date).reversed()))
                .sorted(Comparator.comparing(ProductOrderHistoryView::janCode, Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    public record ProductOrderHistoryView(Long productId,
                                          String janCode,
                                          String productName,
                                          String spec,
                                          Integer baseStockQty,
                                          Integer currentQty,
                                          List<OrderHistoryRow> histories) {
    }

    public record OrderHistoryRow(LocalDate date,
                                  String supplierName,
                                  Integer quantity,
                                  String note) {
    }
}
