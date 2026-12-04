package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.OrderItem;
import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.Stock;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.OrderItemRepository;
import it.maurizioc.marf.repository.OrderRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.service.report.OrderReportRow;
import it.maurizioc.marf.service.report.SalesReportRow;
import it.maurizioc.marf.service.report.StockReportRow;

@SpringBootTest
@Transactional
class AdminReportRepositoryTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private StockRepository stockRepository;

    @Test
    void reportQueriesReturnExpectedRowsAndRespectCompletedSalesAndDates() {
        User user = new User();
        user.setName("Report Customer");
        user.setEmail("report-" + UUID.randomUUID() + "@example.test");
        user = userRepository.save(user);

        Product product = new Product();
        product.setName("Report Bag");
        product.setVariant("Blue");
        product.setPrice(12.50);
        product = productRepository.save(product);
        Long reportProductId = product.getId();

        Order completedOrder = saveOrder(user, OrderStatus.COMPLETED, LocalDateTime.of(2026, 3, 10, 12, 0));
        OrderItem item = new OrderItem();
        item.setOrder(completedOrder);
        item.setProduct(product);
        item.setQuantity(3);
        item.setUnitPrice(new BigDecimal("12.50"));
        orderItemRepository.save(item);

        Order cancelledOrder = saveOrder(user, OrderStatus.CANCELLED, LocalDateTime.of(2026, 3, 11, 12, 0));
        OrderItem cancelledItem = new OrderItem();
        cancelledItem.setOrder(cancelledOrder);
        cancelledItem.setProduct(product);
        cancelledItem.setQuantity(5);
        cancelledItem.setUnitPrice(new BigDecimal("12.50"));
        orderItemRepository.save(cancelledItem);

        Stock stock = new Stock();
        stock.setProduct(product);
        stock.setOrderItem(item);
        stock.setStatus(StockService.SOLD);
        stockRepository.save(stock);
        entityManager.flush();
        entityManager.clear();

        AdminReportService reportService = new AdminReportService(orderRepository, stockRepository);
        List<OrderReportRow> orders = reportService.getOrders(
                LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 10));
        List<SalesReportRow> sales = reportService.getSales(
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));
        List<OrderReportRow> allOrders = reportService.getOrders(null, null);
        List<SalesReportRow> allSales = reportService.getSales(null, null);
        List<StockReportRow> stockRows = reportService.getStock();

        OrderReportRow orderRow = orders.stream()
                .filter(row -> row.orderId().equals(completedOrder.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(OrderStatus.COMPLETED, orderRow.status());
        assertEquals(1L, orderRow.itemCount());
        assertTrue(allOrders.stream().anyMatch(row -> row.orderId().equals(completedOrder.getId())));

        SalesReportRow salesRow = sales.stream()
                .filter(row -> row.productId().equals(reportProductId))
                .findFirst()
                .orElseThrow();
        assertEquals(3L, salesRow.unitsSold());
        assertEquals(0, new BigDecimal("37.50").compareTo(salesRow.grossSales()));
        assertEquals(1L, salesRow.orderCount());
        assertTrue(allSales.stream().anyMatch(row -> row.productId().equals(reportProductId)));

        StockReportRow stockRow = stockRows.stream()
                .filter(row -> row.stockId().equals(stock.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(completedOrder.getId(), stockRow.orderId());
    }

    private Order saveOrder(User user, OrderStatus status, LocalDateTime date) {
        Order order = new Order();
        order.setUser(user);
        order.setDate(date);
        order.setDeliveryType("delivery");
        order.setTotal(new BigDecimal("100.00"));
        order.setStatus(status);
        return orderRepository.save(order);
    }
}
