package it.maurizioc.marf.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.Basket;

public interface BasketRepository extends JpaRepository<Basket, Long> {

    List<Basket> findByUser_Id(Long userId);

    Optional<Basket> findByUser_IdAndProduct_Id(Long userId, Long productId);

    boolean existsByUser_IdAndProduct_Id(Long userId, Long productId);
}
