package it.maurizioc.marf.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.Basket;
import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.OrderItem;
import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.Stock;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.BasketRepository;
import it.maurizioc.marf.repository.OrderItemRepository;
import it.maurizioc.marf.repository.OrderRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.repository.UserRepository;

@Service
public class OrderService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final BasketRepository basketRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockRepository stockRepository;
    private final StockService stockService;

    public OrderService(
            UserRepository userRepository,
            ProductRepository productRepository,
            BasketRepository basketRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            StockRepository stockRepository,
            StockService stockService) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.basketRepository = basketRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.stockRepository = stockRepository;
        this.stockService = stockService;
    }

    @Transactional
    public OrderPlacementResult createFromBasket(Long userId, String deliveryType) {
        if (deliveryType == null || deliveryType.isBlank() || deliveryType.trim().length() > 50) {
            throw new IllegalArgumentException("Delivery type is required and must be at most 50 characters");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        List<Basket> basketItems = basketRepository.findForCheckoutByUserId(userId);
        if (basketItems.isEmpty()) {
            throw new IllegalStateException("Cannot create an order from an empty basket");
        }

        stockService.lockCommissionQueue();
        int commissionCapacity = (int) Math.max(0L,
                StockService.MAX_ACTIVE_COMMISSIONS - stockService.countCommissionedSlots());

        Order order = new Order();
        order.setUser(user);
        order.setDate(LocalDateTime.now());
        order.setDeliveryType(deliveryType.trim());
        order.setTotal(BigDecimal.ZERO);
        orderRepository.save(order);

        List<OrderLineResult> lineResults = new ArrayList<>(basketItems.size());
        int acceptedTotal = 0;
        BigDecimal orderTotal = BigDecimal.ZERO;

        for (Basket basketItem : basketItems) {
            int requestedQuantity = basketItem.getQuantity();
            if (requestedQuantity <= 0) {
                throw new IllegalStateException("Basket contains a non-positive quantity");
            }

            Long productId = basketItem.getProduct().getId();
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
            if (product.getPrice() == null || product.getPrice() < 0) {
                throw new IllegalStateException("Product has an invalid price: " + productId);
            }

            List<Stock> availableStock = stockService.lockAvailableStockForOrder(productId);
            int stockQuantity = Math.min(requestedQuantity, availableStock.size());
            int shortage = requestedQuantity - stockQuantity;
            int commissionedQuantity = Math.min(shortage, commissionCapacity);
            int acceptedQuantity = stockQuantity + commissionedQuantity;

            if (acceptedQuantity > 0) {
                OrderItem orderItem = new OrderItem();
                orderItem.setOrder(order);
                orderItem.setProduct(product);
                orderItem.setQuantity(acceptedQuantity);
                orderItem.setUnitPrice(BigDecimal.valueOf(product.getPrice()));
                orderItemRepository.save(orderItem);
                order.getItems().add(orderItem);

                stockService.markSoldForOrder(availableStock.subList(0, stockQuantity), orderItem);
                if (commissionedQuantity > 0) {
                    stockService.createCommissionedForOrder(product, orderItem, commissionedQuantity);
                    commissionCapacity -= commissionedQuantity;
                }

                orderTotal = orderTotal.add(orderItem.getUnitPrice().multiply(BigDecimal.valueOf(acceptedQuantity)));
                acceptedTotal = Math.addExact(acceptedTotal, acceptedQuantity);
            }

            int unacceptedQuantity = requestedQuantity - acceptedQuantity;
            if (unacceptedQuantity == 0) {
                basketRepository.delete(basketItem);
            } else if (acceptedQuantity > 0) {
                basketItem.setQuantity(unacceptedQuantity);
                basketRepository.save(basketItem);
            }

            lineResults.add(new OrderLineResult(productId, requestedQuantity, acceptedQuantity));
        }

        if (acceptedTotal == 0) {
            throw new IllegalStateException("No items could be accepted for this order");
        }
        order.setTotal(orderTotal);
        orderRepository.save(order);
        return new OrderPlacementResult(order, lineResults);
    }

    @Transactional
    public Order createCommissionOrder(Long userId, Long productId, int quantity, String deliveryType) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        if (deliveryType == null || deliveryType.isBlank() || deliveryType.trim().length() > 50) {
            throw new IllegalArgumentException("Delivery type is required and must be at most 50 characters");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
        if (product.getPrice() == null || product.getPrice() < 0) {
            throw new IllegalStateException("Product has an invalid price: " + productId);
        }

        Order order = new Order();
        order.setUser(user);
        order.setDate(LocalDateTime.now());
        order.setDeliveryType(deliveryType.trim());
        order.setStatus(OrderStatus.PENDING);
        BigDecimal unitPrice = BigDecimal.valueOf(product.getPrice());
        order.setTotal(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        orderRepository.save(order);

        OrderItem orderItem = new OrderItem();
        orderItem.setOrder(order);
        orderItem.setProduct(product);
        orderItem.setQuantity(quantity);
        orderItem.setUnitPrice(unitPrice);
        orderItemRepository.save(orderItem);
        order.getItems().add(orderItem);
        stockService.createCommissionedForOrder(product, orderItem, quantity);
        orderRepository.save(order);
        return order;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrderHistory(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NoSuchElementException("User not found: " + userId);
        }
        return orderRepository.findByUser_IdOrderByDateDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<OrderItem> getOrderItems(Long userId, Long orderId) {
        orderRepository.findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new NoSuchElementException("Order not found for user: " + orderId));
        return orderItemRepository.findByOrder_Id(orderId);
    }

    @Transactional(readOnly = true)
    public Order getOrder(Long userId, Long orderId) {
        return orderRepository.findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new NoSuchElementException("Order not found for user: " + orderId));
    }

    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        return orderRepository.findAllByOrderByDateDesc();
    }

    @Transactional
    public Order updateStatus(Long orderId, OrderStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Order status is required");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + orderId));
        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == newStatus) {
            return order;
        }
        boolean validTransition = (currentStatus == OrderStatus.PENDING
                && (newStatus == OrderStatus.IN_PROGRESS || newStatus == OrderStatus.CANCELLED))
                || (currentStatus == OrderStatus.IN_PROGRESS
                        && (newStatus == OrderStatus.COMPLETED || newStatus == OrderStatus.CANCELLED));
        if (!validTransition) {
            throw new IllegalStateException("Invalid order status transition: " + currentStatus + " -> " + newStatus);
        }
        if (newStatus == OrderStatus.CANCELLED) {
            stockService.releaseForCancelledOrder(orderId);
        }
        order.setStatus(newStatus);
        return orderRepository.save(order);
    }
}
