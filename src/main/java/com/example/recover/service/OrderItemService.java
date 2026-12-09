package com.example.recover.service;

import com.example.recover.dto.*;
import com.example.recover.entity.Product;
import com.example.recover.entity.ReceivingOrderItem;
import com.example.recover.exception.ResourceNotFoundException;
import com.example.recover.repository.ProductRepository;
import com.example.recover.repository.ReceivingOrderItemRepository;
import com.example.recover.utils.CheckStatus;
import com.example.recover.utils.OrderItemConverter;
import com.example.recover.utils.OrderItemListConverter;
import com.example.recover.vo.*;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.util.Strings;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderItemService {

    private final ReceivingOrderItemRepository orderItemRepository;

    private final OrderItemConverter orderItemConverter;

    private final OrderService orderService;

    private final OrderDamageService orderDamageService;

    private final OrderItemListConverter listConverter;

    private final ProductRepository productRepository;

    public Result<PageResponse<OrderItemListVO>> findAllByPage(OrderItemQuery itemQuery) {
        Specification<ReceivingOrderItem> spec = (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(
                    cb.equal(
                            root.get("receivingOrderId"),
                            itemQuery.getOrderId()
                    )
            );

            // supplierCode 模糊查询
            if (itemQuery.getSupplierCode() != null && !itemQuery.getSupplierCode().isBlank()) {
                predicates.add(
                        cb.like(
                                root.get("supplierCode"),
                                "%" + itemQuery.getSupplierCode().trim() + "%"
                        )
                );
            }

            // 确认状态
            if (itemQuery.getCheckStatus() != null) {
                predicates.add(
                        cb.equal(
                                root.get("checkStatus"),
                                itemQuery.getCheckStatus()
                        )
                );
            }

            // 产品
            if (itemQuery.getProductName() != null && !itemQuery.getProductName().isBlank()) {
                predicates.add(
                        cb.like(
                                root.get("productName"),
                                "%" + itemQuery.getProductName().trim() + "%"
                        )
                );
            }

            // barcode 模糊查询
            if (itemQuery.getBarcode() != null && !itemQuery.getBarcode().isBlank()) {
                predicates.add(
                        cb.like(
                                root.get("barcode"),
                                "%" + itemQuery.getBarcode().trim() + "%"
                        )
                );
            }

            return cb.and(
                    predicates.toArray(new Predicate[0])
            );
        };
        Pageable pageable = PageRequest.of(itemQuery.getPageNum(), itemQuery.getPageSize(),
                Sort.by(
                        Sort.Order.asc("expiryDate"),
                        Sort.Order.asc("id")
                )
        );
        return Result.success(PageResponse.of(orderItemRepository.findAll(spec, pageable).map(listConverter::toVo)));
    }

    public Result<OrderItemVO> findById(Long id) {
        ReceivingOrderItem orderItem = orderItemRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(404, "ResourceNotFoundException"));
        OrderItemVO vo= orderItemConverter.toVo(orderItem);
        Result<List<String>> byItemId = orderDamageService.findByItemId(id);
        vo.setDamageImgList(byItemId.getData());
        return Result.success(vo);
    }

    public ReceivingOrderItem findEntityById(Long id) {
        return orderItemRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(404, "ResourceNotFoundException"));
    }

    @Transactional
    public Result<OrderItemVO> create(OrderItemRequest request) {
        ReceivingOrderItem orderItem = new ReceivingOrderItem();
        orderItem.setReceivingOrderId(request.getReceivingOrderId());
        orderItem.setSupplierCode(request.getSupplierCode());
        orderItem.setProductName(request.getProductName());
        orderItem.setBarcode(request.getBarcode());
        orderItem.setOrderQty(request.getOrderQty());
        orderItem.setActualQty(request.getActualQty());
        orderItem.setTotal(request.getTotal());
        orderItem.setExpiryDate(Strings.join(deduplicationList(request.getExpiryDate()), ','));
        orderItem.setUnitPrice(request.getUnitPrice());
        orderItem.setCategory(request.getCategory());
        orderItem.setSugar(request.getSugar());
        orderItem.setCheckStatus(CheckStatus.FAIL);
        orderItem.setDamageQty(request.getDamageQty());
        orderItem.setRemark(request.getRemark());
        orderItem.setCartonQty(request.getCartonQty());
        orderItem.setOtherBoxQty(request.getOtherBoxQty());
        OrderItemVO vo = orderItemConverter.toVo(orderItemRepository.save(orderItem));
        //保存破损图片记录
        orderDamageService.upsert(request.getDamageImgList(), orderItem.getId());
        return Result.success(vo);
    }

    private List<String> deduplicationList(List<String> expiryDate) {
        if (expiryDate == null || expiryDate.size() < 2) {
            return expiryDate;
        }
        return expiryDate.stream().distinct().sorted().toList();
    }

    @Transactional
    public Result<OrderItemVO> update(OrderItemRequest request) {
        ReceivingOrderItem orderItem = findEntityById(request.getId());
        orderItem.setSupplierCode(request.getSupplierCode());
        orderItem.setProductName(request.getProductName());
        orderItem.setBarcode(request.getBarcode());
        orderItem.setOrderQty(request.getOrderQty());
        orderItem.setActualQty(request.getActualQty());
        orderItem.setTotal(request.getTotal());
        orderItem.setExpiryDate(Strings.join(deduplicationList(request.getExpiryDate()), ','));
        orderItem.setUnitPrice(request.getUnitPrice());
        orderItem.setCategory(request.getCategory());
        orderItem.setSugar(request.getSugar());
        orderItem.setCheckStatus(request.getCheckStatus());
        orderItem.setDamageQty(request.getDamageQty());
        orderItem.setRemark(request.getRemark());
        orderItem.setCartonQty(request.getCartonQty());
        orderItem.setOtherBoxQty(request.getOtherBoxQty());
        //保存破损图片记录
        orderDamageService.upsert(request.getDamageImgList(), orderItem.getId());
        return Result.success(orderItemConverter.toVo(orderItemRepository.save(orderItem)));
    }

    @Transactional
    public Result<Boolean> delete(Long id) {
        ReceivingOrderItem item = findEntityById(id);
        orderItemRepository.delete(item);
        return Result.success(true);
    }

    /**
     * 0. 更新order状态
     * 1. 更新 receiving_order_item
     *
     * @param id
     * @param request
     * @return
     */
    @Transactional
    public Result<Boolean> check(Long id, OrderItemCheckRequest request) {
        ReceivingOrderItem orderItem = findEntityById(id);
        orderItem.setBarcode(request.getBarcode());
        orderItem.setExpiryDate(Strings.join(deduplicationList(request.getExpiryDate()), ','));
        orderItem.setCategory(request.getCategory());
        orderItem.setSugar(request.getSugar());
        orderItem.setCheckStatus(request.getStatus());
        orderItem.setTotal(request.getTotal());
        orderItem.setRemark(request.getRemark());
        //更新进价
        Product byBarcode = productRepository.findByBarcode(request.getBarcode());
        if (byBarcode != null) {
            orderItem.setPosPurchasePrice(byBarcode.getPurchasePrice());
        }
        if(request.getStatus().equals(CheckStatus.FAIL)){
            orderItem.setActualQty(request.getActualQty());
            orderItem.setDamageQty(request.getDamageQty());
            //保存破损图片记录
            orderDamageService.upsert(request.getDamageImgList(), id);
        } else {
            orderItem.setActualQty(orderItem.getTotal());
            orderItem.setDamageQty(0);
            orderDamageService.deleteByItemId(id);
        }
        orderItemRepository.save(orderItem);
        orderService.updateProcess(orderItem.getReceivingOrderId());
        return Result.success(true);
    }

    public List<OrderItemExportVO> findAllByOrderId(Long orderId) {
        List<ReceivingOrderItem> byReceivingOrderId = orderItemRepository.findByReceivingOrderId(orderId);
        return byReceivingOrderId.stream().map(orderItemConverter::toExportVo).toList();
    }

    public Result<PageResponse<OrderItemListMobileVO>> findAllByPage(OrderItemMobileQuery itemMobileQuery) {
        Specification<ReceivingOrderItem> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            String keyword = itemMobileQuery.getKeyword();
            String category = itemMobileQuery.getCategory();
            CheckStatus checkStatus = itemMobileQuery.getCheckStatus();
            predicates.add(
                    cb.equal(
                            root.get("receivingOrderId"),
                            itemMobileQuery.getOrderId()
                    )
            );
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword + "%";
                predicates.add(cb.or(
                        cb.like(root.get("productName"), like),
                        cb.like(root.get("supplierCode"), like),
                        cb.like(root.get("barcode"), like)
                ));
            }
            if (category != null && !category.isBlank()) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (checkStatus != null) {
                predicates.add(cb.equal(root.get("checkStatus"), checkStatus));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequest.of(itemMobileQuery.getPageNum(), itemMobileQuery.getPageSize(),
                Sort.by(
                        Sort.Order.asc("expiryDate"),
                        Sort.Order.asc("id")
                )
        );
        return Result.success(PageResponse.of(orderItemRepository.findAll(spec, pageable).map(listConverter::toMobileVo)));
    }

    public Result<PageResponse<OrderItemListBarcodeVO>> findAllByBarcode(OrderItemBarcodeQuery query) {
        Pageable pageable = PageRequest.of(
                query.getPageNum(),
                query.getPageSize()
        );
        return Result.success(PageResponse.of(orderItemRepository.findAllByBarcode(query.getBarcode(), pageable)));
    }

    @Transactional
    public void updatePriceByOrderId(Long orderId) {
        List<ReceivingOrderItem> byReceivingOrderId = orderItemRepository.findByReceivingOrderId(orderId);
        updatePrice(byReceivingOrderId);
    }

    private void updatePrice(List<ReceivingOrderItem> orderItemList) {
        List<String> barcodeList = orderItemList.stream().map(ReceivingOrderItem::getBarcode).distinct().toList();
        if (barcodeList.isEmpty()) {
            return;
        }
        Map<String, Product> barCodeData = getBarCodeData(barcodeList);
        List<ReceivingOrderItem> updateList = new ArrayList<>();
        for (ReceivingOrderItem item : orderItemList) {
            String barcode = StringUtils.trimToNull(item.getBarcode());
            if (barcode == null) {
                continue;
            }
            Product product = barCodeData.get(barcode);
            if (product == null) {
                continue;
            }

            boolean changed = false;

            // 更新进价：商品表进价不为空时，以商品表为准
            if (product.getPurchasePrice() != null
                    && (item.getPosPurchasePrice() == null
                    || item.getPosPurchasePrice()
                    .compareTo(product.getPurchasePrice()) != 0)) {
                item.setPosPurchasePrice(product.getPurchasePrice());
                changed = true;
            }

            if (changed) {
                updateList.add(item);
            }
        }
        if (!updateList.isEmpty()) {
            orderItemRepository.saveAll(updateList);
        }
    }

    private Map<String, Product> getBarCodeData(List<String> barcodeList) {
        if (barcodeList == null || barcodeList.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Product> byBarcodeIn = productRepository.findByBarcodeIn(barcodeList);
        // Barcode -> Product
        return  byBarcodeIn.stream()
                .filter(p -> p.getBarcode() != null)
                .collect(Collectors.toMap(
                        Product::getBarcode,
                        Function.identity(),
                        (a, b) -> a
                ));
    }
}
