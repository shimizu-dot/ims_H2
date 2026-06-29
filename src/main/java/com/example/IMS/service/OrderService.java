package com.example.IMS.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.OrderHeader;
import com.example.IMS.entity.OrderLine;
import com.example.IMS.entity.Product;
import com.example.IMS.entity.Supplier;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.OrderHeaderRepository;
import com.example.IMS.repository.OrderLineRepository;
import com.example.IMS.repository.ProductRepository;
import com.example.IMS.repository.ProductSupplierRepository;
import com.example.IMS.repository.SupplierRepository;

@Service
public class OrderService {

    private final OrderHeaderRepository orderHeaderRepository;
    private final OrderLineRepository orderLineRepository;
    private final ProductRepository productRepository;
    private final ProductSupplierRepository productSupplierRepository;
    private final SupplierRepository supplierRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;

    public OrderService(OrderHeaderRepository orderHeaderRepository,
                        OrderLineRepository orderLineRepository,
                        ProductRepository productRepository,
                        ProductSupplierRepository productSupplierRepository,
                        SupplierRepository supplierRepository,
                        InventoryBalanceRepository inventoryBalanceRepository) {
        this.orderHeaderRepository = orderHeaderRepository;
        this.orderLineRepository = orderLineRepository;
        this.productRepository = productRepository;
        this.productSupplierRepository = productSupplierRepository;
        this.supplierRepository = supplierRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
    }

    public List<OrderHeader> listOrders() {
        return orderHeaderRepository.findAllByOrderByOrderDateDescIdDesc();
    }

    public List<Supplier> listSuppliers() {
        return supplierRepository.findAll();
    }

    public List<ShortageRow> listShortageProducts() {
        return listShortageProducts(null);
    }

    public List<ShortageRow> listShortageProducts(Long supplierId) {
        return listProductsByStockState(supplierId, true);
    }

    public List<ShortageRow> listOtherProducts(Long supplierId) {
        return listProductsByStockState(supplierId, false);
    }

    private List<ShortageRow> listProductsByStockState(Long supplierId, boolean shortageOnly) {
        List<Long> targetProductIds = null;
        if (supplierId != null) {
            targetProductIds = productSupplierRepository.findBySupplierId(supplierId)
                    .stream()
                    .map(ps -> ps.getProductId())
                    .distinct()
                    .toList();
        }

        List<ShortageRow> rows = new ArrayList<>();
        for (Product product : productRepository.findAll()) {
            if (product.isDeleted() || product.isDiscontinued()) {
                continue;
            }
            if (targetProductIds != null && !targetProductIds.contains(product.getId())) {
                continue;
            }
            int currentQty = inventoryBalanceRepository.findByProductId(product.getId())
                    .map(InventoryBalance::getCurrentQty)
                    .orElse(0);
            int baseQty = product.getBaseStockQty() == null ? 0 : product.getBaseStockQty();
            int shortage = Math.max(baseQty - currentQty, 0);
            if (shortageOnly && shortage == 0) {
                continue;
            }
            if (!shortageOnly && shortage > 0) {
                continue;
            }
            int factor = (product.getUnitConversionFactor() == null || product.getUnitConversionFactor() <= 0)
                    ? 1 : product.getUnitConversionFactor();
            int suggestedBox = shortage == 0 ? 1 : Math.max((int) Math.ceil((double) shortage / factor), 1);
            rows.add(new ShortageRow(
                    product.getId(),
                    product.getJanCode(),
                    product.getSpec(),
                    product.getProductName(),
                    baseQty,
                    currentQty,
                    shortage,
                    suggestedBox,
                    product.getPurchasePrice()));
        }
        return rows;
    }

    @Transactional
    public Long createOrderFromSelection(Long supplierId,
                                         LocalDate orderDate,
                                         List<Long> productIds,
                                         Map<Long, Integer> orderQtyByProductId) {
        if (supplierId == null) {
            throw new IllegalArgumentException("仕入先を選択してください");
        }
        if (orderDate == null) {
            throw new IllegalArgumentException("逋ｺ豕ｨ譌･繧貞・蜉帙＠縺ｦ縺上□縺輔＞");
        }
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("注文したい商品を1つ以上選択してください");
        }

        OrderHeader header = new OrderHeader();
        header.setSupplierId(supplierId);
        header.setOrderDate(orderDate);
        header.setStatus("DRAFT");
        header.setOrderNo(buildOrderNo(orderDate));
        header.setTotalAmount(BigDecimal.ZERO);
        header.setRemarks("選択商品から一括作成");
        orderHeaderRepository.save(header);

        BigDecimal total = BigDecimal.ZERO;
        int createdLines = 0;

        for (Long productId : productIds) {
            if (!productSupplierRepository.existsByProductIdAndSupplierId(productId, supplierId)) {
                continue;
            }
            Product product = productRepository.findById(Objects.requireNonNull(productId, "productId must not be null")).orElse(null);
            if (product == null) {
                continue;
            }
            if (product.isDeleted() || product.isDiscontinued()) {
                continue;
            }
            int currentQty = inventoryBalanceRepository.findByProductId(product.getId())
                    .map(InventoryBalance::getCurrentQty)
                    .orElse(0);
            int baseQty = product.getBaseStockQty() == null ? 0 : product.getBaseStockQty();
            int shortage = Math.max(baseQty - currentQty, 0);

            int factor = (product.getUnitConversionFactor() == null || product.getUnitConversionFactor() <= 0)
                    ? 1 : product.getUnitConversionFactor();
            int suggestedQtyBox = shortage == 0 ? 1 : Math.max((int) Math.ceil((double) shortage / factor), 1);
            int requestedQty = orderQtyByProductId == null ? 0 : orderQtyByProductId.getOrDefault(productId, 0);
            int orderQtyBox = requestedQty > 0 ? requestedQty : suggestedQtyBox;
            BigDecimal unitPrice = product.getPurchasePrice() == null ? BigDecimal.ZERO : product.getPurchasePrice();
            BigDecimal lineAmount = unitPrice.multiply(BigDecimal.valueOf(orderQtyBox));

            OrderLine line = new OrderLine();
            line.setOrderId(header.getId());
            line.setProductId(product.getId());
            line.setOrderQtyBox(orderQtyBox);
            line.setUnitPrice(unitPrice);
            line.setLineAmount(lineAmount);
            line.setConvertedQtyPiece(orderQtyBox * factor);
            orderLineRepository.save(line);

            total = total.add(lineAmount);
            createdLines++;
        }

        if (createdLines == 0) {
            throw new IllegalArgumentException("選択商品に注文対象がありません");
        }

        header.setTotalAmount(total);
        orderHeaderRepository.save(header);
        return header.getId();
    }

    @Transactional
    public void issueOrder(Long orderId) {
        orderHeaderRepository.findById(Objects.requireNonNull(orderId, "orderId must not be null")).ifPresent(order -> {
            order.setStatus("ISSUED");
            orderHeaderRepository.save(order);
        });
    }

    public OrderPdfView getOrderPdfView(Long orderId) {
        OrderHeader header = orderHeaderRepository.findById(Objects.requireNonNull(orderId, "orderId must not be null"))
                .orElseThrow(() -> new IllegalArgumentException("注文書が見つかりません"));
        Supplier supplier = supplierRepository.findById(Objects.requireNonNull(header.getSupplierId(), "supplierId must not be null")).orElse(null);

        List<OrderPdfLine> lines = new ArrayList<>();
        for (OrderLine line : orderLineRepository.findByOrderIdOrderByIdAsc(Objects.requireNonNull(orderId, "orderId must not be null"))) {
            Product product = productRepository.findById(Objects.requireNonNull(line.getProductId(), "productId must not be null")).orElse(null);
            lines.add(new OrderPdfLine(
                    product == null ? "-" : product.getJanCode(),
                    product == null ? "-" : product.getSpec(),
                    product == null ? "(商品不明)" : product.getProductName(),
                    line.getOrderQtyBox(),
                    line.getUnitPrice(),
                    line.getLineAmount()));
        }

        return new OrderPdfView(
                header.getId(),
                header.getOrderNo(),
                header.getOrderDate(),
                supplier == null ? "-" : supplier.getName(),
                header.getStatus(),
                header.getTotalAmount(),
                lines);
    }

    private String buildOrderNo(LocalDate date) {
        return String.format("ORD-%s-%04d", date.toString().replace("-", ""), System.currentTimeMillis() % 10000);
    }

    public record ShortageRow(Long productId,
                              String janCode,
                              String spec,
                              String productName,
                              Integer baseStockQty,
                              Integer currentQty,
                              Integer shortageQty,
                              Integer suggestedOrderQtyBox,
                              BigDecimal purchasePrice) {
    }

    public record OrderPdfLine(String janCode,
                               String spec,
                               String productName,
                               Integer orderQtyBox,
                               BigDecimal unitPrice,
                               BigDecimal lineAmount) {
    }

    public record OrderPdfView(Long orderId,
                               String orderNo,
                               LocalDate orderDate,
                               String supplierName,
                               String status,
                               BigDecimal totalAmount,
                               List<OrderPdfLine> lines) {
    }
}


