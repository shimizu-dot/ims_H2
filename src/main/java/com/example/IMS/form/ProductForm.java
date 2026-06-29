package com.example.IMS.form;

import java.util.ArrayList;
import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ProductForm {

    @NotBlank(message = "JANコードは必須です")
    @Pattern(regexp = "^[0-9]{8,14}$", message = "JANコードは8〜14桁の数字で入力してください")
    private String janCode;

    @NotBlank(message = "商品名は必須です")
    @Size(max = 50, message = "商品名は50文字以内で入力してください")
    private String productName;

    private String imagePath;

    @NotBlank(message = "規格は必須です")
    @Size(max = 100, message = "規格は100文字以内で入力してください")
    private String spec;

    @NotNull(message = "カテゴリーIDは必須です")
    private Long categoryId;

    @NotNull(message = "棚番IDは必須です")
    private Long shelfLocationId;

    @NotNull(message = "販売価格は必須です")
    @Min(value = 0, message = "販売価格は0以上の整数で入力してください")
    private Integer sellingPrice;

    @NotNull(message = "基本在庫数は必須です")
    @Min(value = 0, message = "基本在庫数は0以上で入力してください")
    private Integer baseStockQty;

    @NotBlank(message = "在庫単位は必須です")
    @Size(max = 20, message = "在庫単位は20文字以内で入力してください")
    private String stockUnit;

    @NotNull(message = "納入価格は必須です")
    @Min(value = 0, message = "納入価格は0以上の整数で入力してください")
    private Integer purchasePrice;

    @NotBlank(message = "発注単位は必須です")
    @Size(max = 20, message = "発注単位は20文字以内で入力してください")
    private String orderUnit;

    @NotNull(message = "換算係数は必須です")
    @Min(value = 1, message = "換算係数は1以上で入力してください")
    private Integer unitConversionFactor;
    private boolean ecCheck;

    private List<Long> supplierIds = new ArrayList<>();
    private List<Integer> supplierPurchasePrices = new ArrayList<>();
    private List<String> supplierOrderUnits = new ArrayList<>();
    private List<Integer> supplierUnitConversionFactors = new ArrayList<>();

    public String getJanCode() { return janCode; }
    public void setJanCode(String janCode) { this.janCode = janCode; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getShelfLocationId() { return shelfLocationId; }
    public void setShelfLocationId(Long shelfLocationId) { this.shelfLocationId = shelfLocationId; }
    public Integer getSellingPrice() { return sellingPrice; }
    public void setSellingPrice(Integer sellingPrice) { this.sellingPrice = sellingPrice; }
    public Integer getBaseStockQty() { return baseStockQty; }
    public void setBaseStockQty(Integer baseStockQty) { this.baseStockQty = baseStockQty; }
    public String getStockUnit() { return stockUnit; }
    public void setStockUnit(String stockUnit) { this.stockUnit = stockUnit; }
    public Integer getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(Integer purchasePrice) { this.purchasePrice = purchasePrice; }
    public String getOrderUnit() { return orderUnit; }
    public void setOrderUnit(String orderUnit) { this.orderUnit = orderUnit; }
    public Integer getUnitConversionFactor() { return unitConversionFactor; }
    public void setUnitConversionFactor(Integer unitConversionFactor) { this.unitConversionFactor = unitConversionFactor; }
    public boolean isEcCheck() { return ecCheck; }
    public void setEcCheck(boolean ecCheck) { this.ecCheck = ecCheck; }
    public List<Long> getSupplierIds() { return supplierIds; }
    public void setSupplierIds(List<Long> supplierIds) { this.supplierIds = supplierIds; }
    public List<Integer> getSupplierPurchasePrices() { return supplierPurchasePrices; }
    public void setSupplierPurchasePrices(List<Integer> supplierPurchasePrices) { this.supplierPurchasePrices = supplierPurchasePrices; }
    public List<String> getSupplierOrderUnits() { return supplierOrderUnits; }
    public void setSupplierOrderUnits(List<String> supplierOrderUnits) { this.supplierOrderUnits = supplierOrderUnits; }
    public List<Integer> getSupplierUnitConversionFactors() { return supplierUnitConversionFactors; }
    public void setSupplierUnitConversionFactors(List<Integer> supplierUnitConversionFactors) { this.supplierUnitConversionFactors = supplierUnitConversionFactors; }
}
