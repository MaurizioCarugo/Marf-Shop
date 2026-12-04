package it.maurizioc.marf.service;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.repository.ProductRepository;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> getCatalog() {
        return productRepository.findAll();
    }

    public Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
    }

    public List<Product> searchCatalog(String category, String name, Double minPrice, Double maxPrice) {
        if (minPrice != null && minPrice < 0 || maxPrice != null && maxPrice < 0) {
            throw new IllegalArgumentException("Price filters cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new IllegalArgumentException("Minimum price cannot exceed maximum price");
        }
        return productRepository.searchCatalog(blankToNull(category), blankToNull(name), minPrice, maxPrice);
    }

    @Transactional
    public Product createProduct(Product product) {
        validateProduct(product);
        product.setId(null);
        product.setName(product.getName().trim());
        product.setCategory(product.getCategory().trim());
        return productRepository.save(product);
    }

    @Transactional
    public Product updateProduct(Long productId, Product updatedProduct) {
        validateProduct(updatedProduct);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
        product.setName(updatedProduct.getName().trim());
        product.setVariant(updatedProduct.getVariant());
        product.setDescription(updatedProduct.getDescription());
        product.setPrice(updatedProduct.getPrice());
        product.setCategory(updatedProduct.getCategory().trim());
        product.setImagePath(updatedProduct.getImagePath());
        product.setCustomizable(updatedProduct.isCustomizable());
        return productRepository.save(product);
    }

    @Transactional
    public void deleteProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
        productRepository.delete(product);
    }

    private void validateProduct(Product product) {
        if (product == null
                || product.getName() == null || product.getName().isBlank()
                || product.getCategory() == null || product.getCategory().isBlank()
                || product.getName().trim().length() > 255
                || product.getCategory().trim().length() > 100
                || product.getPrice() == null
                || product.getPrice() < 0 || product.getPrice() > 99_999_999.99) {
            throw new IllegalArgumentException("Product name, category, and a non-negative price are required");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
