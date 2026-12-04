package it.maurizioc.marf.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.repository.OrderRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.service.report.OrderReportRow;
import it.maurizioc.marf.service.report.SalesReportRow;
import it.maurizioc.marf.service.report.StockReportRow;

@Service
@Transactional(readOnly = true)
public class AdminReportService {

    private final OrderRepository orderRepository;
    private final StockRepository stockRepository;

    public AdminReportService(OrderRepository orderRepository, StockRepository stockRepository) {
        this.orderRepository = orderRepository;
        this.stockRepository = stockRepository;
    }

    public List<OrderReportRow> getOrders(LocalDate from, LocalDate to) {
        return orderRepository.findAdminReportRows(toStartOfDay(from), toEndOfDay(to));
    }

    public List<SalesReportRow> getSales(LocalDate from, LocalDate to) {
        return orderRepository.findSalesReportRows(
                OrderStatus.COMPLETED, toStartOfDay(from), toEndOfDay(to));
    }

    public List<StockReportRow> getStock() {
        return stockRepository.findStockReportRows();
    }

    private LocalDateTime toStartOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    private LocalDateTime toEndOfDay(LocalDate date) {
        return date == null ? null : date.atTime(LocalTime.MAX);
    }
}
