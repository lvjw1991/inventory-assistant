package com.example.recover.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class InventoryStockVO {

    private String barcode;

    private BigDecimal stock;

}
