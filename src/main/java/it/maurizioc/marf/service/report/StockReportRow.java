package it.maurizioc.marf.service.report;

import java.time.Instant;

public record StockReportRow(
        Long stockId,
        Long productId,
        String productName,
        String variant,
        String status,
        Instant dateAdded,
        Long orderId) {
}
