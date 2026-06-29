package com.example.IMS.model;

public class ShelfListRow {
    private Long id;
    private String shelfName;
    private Integer shelfNumber;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getShelfName() { return shelfName; }
    public void setShelfName(String shelfName) { this.shelfName = shelfName; }

    public Integer getShelfNumber() { return shelfNumber; }
    public void setShelfNumber(Integer shelfNumber) { this.shelfNumber = shelfNumber; }

    public String getDisplayCode() {
        return String.format("%s%02d", shelfName, shelfNumber);
    }
}
