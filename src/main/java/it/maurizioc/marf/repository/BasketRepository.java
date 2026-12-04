package it.maurizioc.marf.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.maurizioc.marf.model.Basket;

public interface BasketRepository extends JpaRepository<Basket, Long> {

    List<Basket> findByUser_Id(Long userId);

    Optional<Basket> findByUser_IdAndProduct_Id(Long userId, Long productId);

    boolean existsByUser_IdAndProduct_Id(Long userId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select basket from Basket basket join fetch basket.product "
            + "where basket.user.id = :userId order by basket.id")
    List<Basket> findForCheckoutByUserId(@Param("userId") Long userId);
}
