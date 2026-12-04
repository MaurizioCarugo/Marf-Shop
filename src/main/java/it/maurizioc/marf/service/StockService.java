package it.maurizioc.marf.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.OrderItem;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.Stock;
import it.maurizioc.marf.repository.CommissionQueueLockRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;

@Service
public class StockService {

    public static final String AVAILABLE = "available";
    public static final String COMMISSIONED = "commissioned";
    public static final String SOLD = "sold";
    public static final String REMOVED = "removed";
    public static final int MAX_ACTIVE_COMMISSIONS = 5;

    private final StockRepository stockRepository;
    private final ProductRepository productRepository;
    private final CommissionQueueLockRepository queueLockRepository;
    private final ApplicationEventPublisher eventPublisher;

    public StockService(
            StockRepository stockRepository,
            ProductRepository productRepository,
            CommissionQueueLockRepository queueLockRepository,
            ApplicationEventPublisher eventPublisher) {
        this.stockRepository = stockRepository;
        this.productRepository = productRepository;
        this.queueLockRepository = queueLockRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public long countAvailable(Long productId) {
        return stockRepository.countByStatusAndProduct_Id(AVAILABLE, productId);
    }

    @Transactional(readOnly = true)
    public long countCommissionedSlots() {
        return stockRepository.countByStatus(COMMISSIONED);
    }

    @Transactional(readOnly = true)
    public List<Stock> getAvailableStock(Long productId) {
        return stockRepository.findByProduct_IdAndStatusOrderByDateAddedAsc(productId, AVAILABLE);
    }

    @Transactional(readOnly = true)
    public List<Stock> getAvailableStock() {
        return stockRepository.findByStatusOrderByDateAddedAsc(AVAILABLE);
    }

    @Transactional(readOnly = true)
    public List<Stock> getCommissionedStock() {
        return stockRepository.findByStatusOrderByDateAddedAsc(COMMISSIONED);
    }

    @Transactional(readOnly = true)
    public List<Stock> getAllStock() {
        return stockRepository.findAllByOrderByDateAddedAsc();
    }

    @Transactional
    public List<Stock> addAvailableStock(Long productId, int quantity) {
        requirePositiveQuantity(quantity);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));

        List<Stock> stockUnits = new ArrayList<>(quantity);
        for (int i = 0; i < quantity; i++) {
            Stock stock = new Stock();
            stock.setProduct(product);
            stock.setStatus(AVAILABLE);
            stockUnits.add(stock);
        }
        List<Stock> savedStock = stockRepository.saveAll(stockUnits);
        eventPublisher.publishEvent(new StockAvailabilityEvent(productId));
        return savedStock;
    }

    @Transactional
    public Stock updateStatus(Long stockId, String newStatus) {
        if (!SOLD.equals(newStatus) && !REMOVED.equals(newStatus)) {
            throw new IllegalArgumentException("Stock can only be moved to sold or removed");
        }

        lockCommissionQueue();
        Stock stock = stockRepository.findById(stockId)
                .orElseThrow(() -> new NoSuchElementException("Stock not found: " + stockId));
        if (newStatus.equals(stock.getStatus())) {
            return stock;
        }
        if (SOLD.equals(stock.getStatus()) || REMOVED.equals(stock.getStatus())) {
            throw new IllegalStateException("Terminal stock status cannot be changed");
        }
        if (COMMISSIONED.equals(stock.getStatus())
                && REMOVED.equals(newStatus)
                && stock.getOrderItem() != null) {
            throw new IllegalStateException("An order-linked commission cannot be removed independently");
        }
        stock.setStatus(newStatus);
        return stockRepository.save(stock);
    }

    void lockCommissionQueue() {
        queueLockRepository.ensureSingletonExists();
        queueLockRepository.findSingletonForUpdate()
                .orElseThrow(() -> new IllegalStateException("Commission queue lock row could not be initialized"));
    }

    List<Stock> lockAvailableStockForOrder(Long productId) {
        return stockRepository.findAvailableForUpdate(productId);
    }

    void markSoldForOrder(List<Stock> stockUnits, OrderItem orderItem) {
        for (Stock stock : stockUnits) {
            if (!AVAILABLE.equals(stock.getStatus())
                    || !Objects.equals(stock.getProduct().getId(), orderItem.getProduct().getId())) {
                throw new IllegalStateException("Only available stock for the order product can be sold");
            }
            stock.setStatus(SOLD);
            stock.setOrderItem(orderItem);
        }
        stockRepository.saveAll(stockUnits);
    }

    List<Stock> createCommissionedForOrder(Product product, OrderItem orderItem, int quantity) {
        requirePositiveQuantity(quantity);
        if (product == null || orderItem == null
                || orderItem.getProduct() == null
                || !Objects.equals(product.getId(), orderItem.getProduct().getId())) {
            throw new IllegalArgumentException("Commission stock must reference its order item product");
        }
        lockCommissionQueue();
        long activeCommissions = stockRepository.countByStatus(COMMISSIONED);
        if (activeCommissions + quantity > MAX_ACTIVE_COMMISSIONS) {
            throw new IllegalStateException("Commission queue capacity exceeded");
        }

        List<Stock> stockUnits = new ArrayList<>(quantity);
        for (int i = 0; i < quantity; i++) {
            Stock stock = new Stock();
            stock.setProduct(product);
            stock.setOrderItem(orderItem);
            stock.setStatus(COMMISSIONED);
            stockUnits.add(stock);
        }
        return stockRepository.saveAll(stockUnits);
    }

    void releaseForCancelledOrder(Long orderId) {
        lockCommissionQueue();
        List<Stock> orderStock = stockRepository.findByOrderItem_Order_Id(orderId);
        Set<Long> newlyAvailableProductIds = new LinkedHashSet<>();
        for (Stock stock : orderStock) {
            if (SOLD.equals(stock.getStatus())) {
                stock.setStatus(AVAILABLE);
                stock.setOrderItem(null);
                newlyAvailableProductIds.add(stock.getProduct().getId());
            } else if (COMMISSIONED.equals(stock.getStatus())) {
                stock.setStatus(REMOVED);
            }
        }
        stockRepository.saveAll(orderStock);
        newlyAvailableProductIds.forEach(productId ->
                eventPublisher.publishEvent(new StockAvailabilityEvent(productId)));
    }

    private void requirePositiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
    }
}
