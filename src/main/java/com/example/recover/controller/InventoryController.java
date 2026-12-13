package com.example.recover.controller;

import com.example.recover.entity.Inventory;
import com.example.recover.service.InventoryService;
import com.example.recover.vo.InventoryStockVO;
import com.example.recover.vo.PageResponse;
import com.example.recover.vo.Result;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    /**
     * 1. 库存分页查询
     */
    @GetMapping
    public Result<PageResponse<Inventory>> page(
            @RequestParam(required = false) String barcode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return Result.success(
                inventoryService.page(barcode, page, size)
        );
    }

    /**
     * 2. Excel 全量导入
     */
    @PostMapping("/import")
    public Result<Boolean> importInventory(
            @RequestParam("file") MultipartFile file)
            throws IOException {

        return Result.success(
                inventoryService.importInventory(file)
        );
    }

    /**
     * 3. 手机扫码查询库存
     */
    @GetMapping("/barcode/{barcode}")
    public Result<InventoryStockVO> getStock(
            @PathVariable String barcode) {

        return Result.success(
                inventoryService.getStock(barcode)
        );
    }
}
