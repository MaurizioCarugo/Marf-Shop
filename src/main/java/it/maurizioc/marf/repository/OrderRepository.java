package it.maurizioc.marf.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUser_IdOrderByDateDesc(Long userId);
}
