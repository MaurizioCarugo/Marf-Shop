package it.maurizioc.marf.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.maurizioc.marf.model.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByCategoryIgnoreCase(String category);

    List<Product> findByNameContainingIgnoreCase(String name);

    List<Product> findByCategoryIgnoreCaseAndNameContainingIgnoreCase(String category, String name);

    List<Product> findByPriceBetween(Double minPrice, Double maxPrice);

    @Query("select product from Product product where "
            + "(:category is null or lower(product.category) = lower(:category)) and "
            + "(:name is null or lower(product.name) like lower(concat('%', :name, '%'))) and "
            + "(:minPrice is null or product.price >= :minPrice) and "
            + "(:maxPrice is null or product.price <= :maxPrice)")
    List<Product> searchCatalog(
            @Param("category") String category,
            @Param("name") String name,
            @Param("minPrice") Double minPrice,
            @Param("maxPrice") Double maxPrice);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select product from Product product where product.id = :productId")
    Optional<Product> findByIdForUpdate(@Param("productId") Long productId);
}
