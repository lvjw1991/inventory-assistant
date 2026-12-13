package com.example.recover.repository;

import com.example.recover.entity.Inventory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {

    // 根据条码模糊分页查询
    Page<Inventory> findByBarcodeContaining(
            String barcode, Pageable pageable);

    // 根据完整条码查询
    Optional<Inventory> findByBarcode(String barcode);

    // 全量删除
    void deleteAllInBatch();
}
