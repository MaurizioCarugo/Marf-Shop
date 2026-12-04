package it.maurizioc.marf.service;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.Basket;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.BasketRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class BasketService {

    private final BasketRepository basketRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public BasketService(
            BasketRepository basketRepository,
            UserRepository userRepository,
            ProductRepository productRepository) {
        this.basketRepository = basketRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    public List<Basket> getBasket(Long userId) {
        requireUser(userId);
        return basketRepository.findByUser_Id(userId);
    }

    @Transactional
    public Basket addProduct(Long userId, Long productId, int quantity) {
        requirePositiveQuantity(quantity);
        User user = requireUser(userId);
        Product product = requireProduct(productId);
        Basket basket = basketRepository.findByUser_IdAndProduct_Id(userId, productId)
                .orElseGet(() -> {
                    Basket newBasket = new Basket();
                    newBasket.setUser(user);
                    newBasket.setProduct(product);
                    newBasket.setQuantity(0);
                    return newBasket;
                });
        basket.setQuantity(Math.addExact(basket.getQuantity(), quantity));
        return basketRepository.save(basket);
    }

    @Transactional
    public Basket updateQuantity(Long userId, Long productId, int quantity) {
        requirePositiveQuantity(quantity);
        requireUser(userId);
        Basket basket = basketRepository.findByUser_IdAndProduct_Id(userId, productId)
                .orElseThrow(() -> new NoSuchElementException("Basket item not found"));
        basket.setQuantity(quantity);
        return basketRepository.save(basket);
    }

    @Transactional
    public void removeProduct(Long userId, Long productId) {
        requireUser(userId);
        basketRepository.findByUser_IdAndProduct_Id(userId, productId)
                .ifPresent(basketRepository::delete);
    }

    @Transactional
    public void clearBasket(Long userId) {
        requireUser(userId);
        basketRepository.deleteAll(basketRepository.findByUser_Id(userId));
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
    }

    private Product requireProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
    }

    private void requirePositiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
    }
}
