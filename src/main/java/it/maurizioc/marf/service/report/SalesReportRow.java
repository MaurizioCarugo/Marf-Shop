package it.maurizioc.marf.service.report;

import java.math.BigDecimal;

public record SalesReportRow(
        Long productId,
        String productName,
        String variant,
        Long unitsSold,
        BigDecimal grossSales,
        Long orderCount) {
}
