package it.maurizioc.marf.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.Stock;

public interface StockRepository extends JpaRepository<Stock, Long> {

    long countByStatus(String status);

    long countByStatusAndProduct_Id(String status, Long productId);

    List<Stock> findByStatusOrderByDateAddedAsc(String status);
}
