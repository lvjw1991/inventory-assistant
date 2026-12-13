package com.example.recover.service;



import com.example.recover.dto.InventoryImportDTO;
import com.example.recover.entity.Inventory;
import com.example.recover.exception.ResourceNotFoundException;
import com.example.recover.repository.InventoryRepository;
import com.example.recover.utils.ExcelUtils;
import com.example.recover.vo.InventoryStockVO;
import com.example.recover.vo.PageResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;

    /**
     * 库存分页查询
     */
    @Transactional(readOnly = true)
    public PageResponse<Inventory> page(
            String barcode, int page, int size) {

        if (page < 0 || size < 1 || size > 200) {
            throw new IllegalArgumentException(
                    "Invalid pagination parameters");
        }

        Pageable pageable = PageRequest.of(page, size);

        Page<Inventory> result;

        if (barcode == null || barcode.isBlank()) {
            result = inventoryRepository.findAll(pageable);
        } else {
            result = inventoryRepository.findByBarcodeContaining(
                    barcode.trim(), pageable);
        }

        return PageResponse.of(result);
    }

    /**
     * Excel 全量导入库存
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean importInventory(MultipartFile file)
            throws IOException {

        // 1. 文件判空
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Excel file cannot be empty");
        }

        // 2. EasyExcel 解析
        List<InventoryImportDTO> rows =
                ExcelUtils.read(file, InventoryImportDTO.class);

        if (rows == null || rows.isEmpty()) {
            throw new IllegalArgumentException(
                    "Excel contains no inventory data");
        }

        // 3. 校验数据
        Map<String, BigDecimal> inventoryMap =
                new LinkedHashMap<>();

        for (int i = 0; i < rows.size(); i++) {

            InventoryImportDTO row = rows.get(i);
            int rowNum = i + 2;

            if (row == null) {
                throw new IllegalArgumentException(
                        "Empty data at row " + rowNum);
            }

            String barcode = row.getBarcode() == null
                    ? "" : row.getBarcode().trim();

            BigDecimal stock = row.getStock();

            if (barcode.isEmpty()) {
                throw new IllegalArgumentException(
                        "Barcode is empty at row " + rowNum);
            }

            if (barcode.length() > 64) {
                throw new IllegalArgumentException(
                        "Barcode exceeds 64 characters at row " + rowNum);
            }

            if (inventoryMap.containsKey(barcode)) {
                throw new IllegalArgumentException(
                        "Duplicate barcode at row " + rowNum
                                + ": " + barcode);
            }

            if (stock == null) {
                throw new IllegalArgumentException(
                        "Stock is empty at row " + rowNum);
            }

            if ( stock.stripTrailingZeros().scale() > 2
                    || stock.compareTo(
                    new BigDecimal("9999999999.99")) > 0) {

                throw new IllegalArgumentException(
                        "Invalid stock at row " + rowNum);
            }

            inventoryMap.put(barcode, stock);
        }

        // 4. 构建实体
        List<Inventory> inventoryList =
                inventoryMap.entrySet()
                        .stream()
                        .map(entry -> {
                            Inventory inventory = new Inventory();
                            inventory.setBarcode(entry.getKey());
                            inventory.setStock(entry.getValue());
                            return inventory;
                        })
                        .toList();

        // 5. 全量覆盖
        inventoryRepository.deleteAllInBatch();
        inventoryRepository.saveAll(inventoryList);
        return true;
    }

    /**
     * 手机扫码查询库存数量
     */
    @Transactional(readOnly = true)
    public InventoryStockVO getStock(String barcode) {

        if (barcode == null || barcode.isBlank()) {
            throw new IllegalArgumentException("Barcode cannot be empty");
        }

        String value = barcode.trim();

        Inventory inventory = inventoryRepository.findByBarcode(value)
                .orElseThrow(() -> new ResourceNotFoundException(404, "ResourceNotFoundException"));
        return new InventoryStockVO(
                inventory.getBarcode(),
                inventory.getStock()
        );
    }
}
