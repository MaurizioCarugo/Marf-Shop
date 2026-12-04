package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.repository.OrderRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.service.report.OrderReportRow;
import it.maurizioc.marf.service.report.SalesReportRow;
import it.maurizioc.marf.service.report.StockReportRow;

@ExtendWith(MockitoExtension.class)
class AdminReportServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private StockRepository stockRepository;

    @InjectMocks
    private AdminReportService adminReportService;

    @Test
    void appliesInclusiveDateRangeToOrderReport() {
        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);
        List<OrderReportRow> rows = List.of();
        when(orderRepository.findAdminReportRows(from.atStartOfDay(), to.atTime(LocalTime.MAX)))
                .thenReturn(rows);

        assertEquals(rows, adminReportService.getOrders(from, to));

        verify(orderRepository).findAdminReportRows(from.atStartOfDay(), to.atTime(LocalTime.MAX));
    }

    @Test
    void limitsSalesReportToCompletedOrdersAndDateRange() {
        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);
        List<SalesReportRow> rows = List.of();
        when(orderRepository.findSalesReportRows(OrderStatus.COMPLETED, from.atStartOfDay(), to.atTime(LocalTime.MAX)))
                .thenReturn(rows);

        assertEquals(rows, adminReportService.getSales(from, to));

        verify(orderRepository).findSalesReportRows(
                OrderStatus.COMPLETED, from.atStartOfDay(), to.atTime(LocalTime.MAX));
    }

    @Test
    void exportsCurrentStockSnapshot() {
        List<StockReportRow> rows = List.of();
        when(stockRepository.findStockReportRows()).thenReturn(rows);

        assertEquals(rows, adminReportService.getStock());

        verify(stockRepository).findStockReportRows();
    }
}
