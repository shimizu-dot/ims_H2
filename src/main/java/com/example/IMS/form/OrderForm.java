package com.example.IMS.form;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public class OrderForm {

    @NotNull(message = "取引先IDは必須です")
    private Long supplierId;

    @NotNull(message = "発注日は必須です")
    private LocalDate orderDate;

    @NotNull(message = "商品IDは必須です")
    private Long productId;

    @NotNull(message = "発注数量(箱)は必須です")
    private Integer orderQtyBox;

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Integer getOrderQtyBox() { return orderQtyBox; }
    public void setOrderQtyBox(Integer orderQtyBox) { this.orderQtyBox = orderQtyBox; }
}
