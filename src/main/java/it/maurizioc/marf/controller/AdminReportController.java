package it.maurizioc.marf.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import it.maurizioc.marf.service.AdminReportService;

@RestController
@RequestMapping("/admin/reports")
public class AdminReportController {

    private static final MediaType CSV_UTF_8 = MediaType.parseMediaType("text/csv;charset=UTF-8");
    private static final List<String> ORDER_HEADERS = List.of(
            "ID ordine", "Data", "Nome cliente", "Email cliente", "Stato",
            "Tipo consegna", "Totale", "Righe ordine");
    private static final List<String> SALES_HEADERS = List.of(
            "ID prodotto", "Prodotto", "Variante", "Unità vendute", "Fatturato lordo", "Ordini");
    private static final List<String> STOCK_HEADERS = List.of(
            "ID stock", "ID prodotto", "Prodotto", "Variante", "Stato", "Data inserimento", "ID ordine");

    private final AdminReportService adminReportService;

    public AdminReportController(AdminReportService adminReportService) {
        this.adminReportService = adminReportService;
    }

    @GetMapping("/orders.csv")
    public ResponseEntity<byte[]> exportOrders(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        validateDateRange(from, to);
        List<Object[]> rows = adminReportService.getOrders(from, to).stream()
                .map(row -> new Object[] {
                        row.orderId(), row.orderDate(), row.customerName(), row.customerEmail(),
                        row.status(), row.deliveryType(), row.total(), row.itemCount()
                })
                .toList();
        return csvDownload("orders.csv", ORDER_HEADERS, rows);
    }

    @GetMapping("/sales.csv")
    public ResponseEntity<byte[]> exportSales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        validateDateRange(from, to);
        List<Object[]> rows = adminReportService.getSales(from, to).stream()
                .map(row -> new Object[] {
                        row.productId(), row.productName(), row.variant(),
                        row.unitsSold(), row.grossSales(), row.orderCount()
                })
                .toList();
        return csvDownload("sales.csv", SALES_HEADERS, rows);
    }

    @GetMapping("/stock.csv")
    public ResponseEntity<byte[]> exportStock() {
        List<Object[]> rows = adminReportService.getStock().stream()
                .map(row -> new Object[] {
                        row.stockId(), row.productId(), row.productName(), row.variant(),
                        row.status(), row.dateAdded(), row.orderId()
                })
                .toList();
        return csvDownload("stock.csv", STOCK_HEADERS, rows);
    }

    private ResponseEntity<byte[]> csvDownload(String filename, List<String> headers, List<Object[]> rows) {
        return ResponseEntity.ok()
                .contentType(CSV_UTF_8)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(CsvWriter.toUtf8(headers, rows));
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must be on or before 'to'");
        }
    }
}
