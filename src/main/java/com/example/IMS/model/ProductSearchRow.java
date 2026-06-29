package com.example.IMS.model;

public class ProductSearchRow {
    private Long id;
    private String janCode;
    private String productName;
    private String spec;
    private String imagePath;
    private Integer baseStockQty;
    private Integer currentQty;
    private Boolean discontinued;
    private Boolean ecCheck;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getJanCode() { return janCode; }
    public void setJanCode(String janCode) { this.janCode = janCode; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public Integer getBaseStockQty() { return baseStockQty; }
    public void setBaseStockQty(Integer baseStockQty) { this.baseStockQty = baseStockQty; }
    public Integer getCurrentQty() { return currentQty; }
    public void setCurrentQty(Integer currentQty) { this.currentQty = currentQty; }
    public Boolean getDiscontinued() { return discontinued; }
    public void setDiscontinued(Boolean discontinued) { this.discontinued = discontinued; }
    public Boolean getEcCheck() { return ecCheck; }
    public void setEcCheck(Boolean ecCheck) { this.ecCheck = ecCheck; }
}
