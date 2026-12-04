package it.maurizioc.marf.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByCategoryIgnoreCase(String category);

    List<Product> findByNameContainingIgnoreCase(String name);

    List<Product> findByCategoryIgnoreCaseAndNameContainingIgnoreCase(String category, String name);

    List<Product> findByPriceBetween(Double minPrice, Double maxPrice);
}
