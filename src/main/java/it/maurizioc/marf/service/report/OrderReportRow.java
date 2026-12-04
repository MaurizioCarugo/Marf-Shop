package it.maurizioc.marf.service.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import it.maurizioc.marf.model.OrderStatus;

public record OrderReportRow(
        Long orderId,
        LocalDateTime orderDate,
        String customerName,
        String customerEmail,
        OrderStatus status,
        String deliveryType,
        BigDecimal total,
        Long itemCount) {
}
