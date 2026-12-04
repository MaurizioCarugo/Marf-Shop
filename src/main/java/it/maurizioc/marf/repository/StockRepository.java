package it.maurizioc.marf.repository;

import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.Stock;
import it.maurizioc.marf.service.report.StockReportRow;

public interface StockRepository extends JpaRepository<Stock, Long> {

    long countByStatus(String status);

    long countByStatusAndProduct_Id(String status, Long productId);

    List<Stock> findByStatusOrderByDateAddedAsc(String status);

    List<Stock> findAllByOrderByDateAddedAsc();

    List<Stock> findByProduct_IdAndStatusOrderByDateAddedAsc(Long productId, String status);

    List<Stock> findByOrderItem_Order_Id(Long orderId);

    @Query("select new it.maurizioc.marf.service.report.StockReportRow("
            + "stock.id, product.id, product.name, product.variant, stock.status, stock.dateAdded, purchase.id) "
            + "from Stock stock join stock.product product "
            + "left join stock.orderItem item left join item.order purchase "
            + "order by stock.dateAdded asc, stock.id asc")
    List<StockReportRow> findStockReportRows();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select stock from Stock stock where stock.product.id = :productId "
            + "and stock.status = 'available' order by stock.dateAdded asc, stock.id asc")
    List<Stock> findAvailableForUpdate(@Param("productId") Long productId);
}
