package com.example.IMS.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "shelf_locations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_shelf_name_number", columnNames = {"shelf_name", "shelf_number"})
})
public class ShelfLocation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shelf_name", nullable = false, length = 1)
    private String shelfName;

    @Column(name = "shelf_number", nullable = false)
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
