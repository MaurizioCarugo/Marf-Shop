package it.maurizioc.marf.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.service.report.OrderReportRow;
import it.maurizioc.marf.service.report.SalesReportRow;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUser_IdOrderByDateDesc(Long userId);

    List<Order> findAllByOrderByDateDesc();

    Optional<Order> findByIdAndUser_Id(Long orderId, Long userId);

    @Query("select new it.maurizioc.marf.service.report.OrderReportRow("
            + "purchase.id, purchase.date, customer.name, customer.email, purchase.status, "
            + "purchase.deliveryType, purchase.total, count(item.id)) "
            + "from Order purchase join purchase.user customer left join purchase.items item "
            + "where (:from is null or purchase.date >= :from) "
            + "and (:toInclusive is null or purchase.date <= :toInclusive) "
            + "group by purchase.id, purchase.date, customer.name, customer.email, purchase.status, "
            + "purchase.deliveryType, purchase.total "
            + "order by purchase.date desc, purchase.id desc")
    List<OrderReportRow> findAdminReportRows(
            @Param("from") LocalDateTime from,
            @Param("toInclusive") LocalDateTime toInclusive);

    @Query("select new it.maurizioc.marf.service.report.SalesReportRow("
            + "product.id, product.name, product.variant, sum(item.quantity), "
            + "sum(item.unitPrice * item.quantity), count(distinct purchase.id)) "
            + "from OrderItem item join item.order purchase join item.product product "
            + "where purchase.status = :status "
            + "and (:from is null or purchase.date >= :from) "
            + "and (:toInclusive is null or purchase.date <= :toInclusive) "
            + "group by product.id, product.name, product.variant "
            + "order by product.name, product.variant")
    List<SalesReportRow> findSalesReportRows(
            @Param("status") OrderStatus status,
            @Param("from") LocalDateTime from,
            @Param("toInclusive") LocalDateTime toInclusive);
}
