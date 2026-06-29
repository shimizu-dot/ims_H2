package com.example.IMS.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.IMS.entity.InventoryBalance;
import com.example.IMS.entity.Product;
import com.example.IMS.repository.InventoryBalanceRepository;
import com.example.IMS.repository.ProductRepository;

@Service
public class ForecastService {

    private final ProductRepository productRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;

    public ForecastService(ProductRepository productRepository, InventoryBalanceRepository inventoryBalanceRepository) {
        this.productRepository = productRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
    }

    public List<ForecastRow> forecastRows() {
        List<ForecastRow> rows = new ArrayList<>();
        for (Product product : productRepository.findAll()) {
            int currentQty = inventoryBalanceRepository.findByProductId(product.getId())
                    .map(InventoryBalance::getCurrentQty)
                    .orElse(0);
            int recommended = Math.max(product.getBaseStockQty() - currentQty, 0);
            rows.add(new ForecastRow(product.getProductCode(), product.getProductName(), product.getBaseStockQty(), currentQty,
                    recommended));
        }
        return rows;
    }

    public record ForecastRow(String productCode, String productName, Integer baseStockQty, Integer currentQty,
                              Integer recommendedOrderQty) {}
}
