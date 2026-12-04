package it.maurizioc.marf.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.model.Wishlist;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.repository.WishlistRepository;

@Service
@Transactional(readOnly = true)
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public WishlistService(
            WishlistRepository wishlistRepository,
            UserRepository userRepository,
            ProductRepository productRepository) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    public List<Wishlist> getWishlist(Long userId) {
        requireUser(userId);
        return wishlistRepository.findByUser_Id(userId);
    }

    @Transactional
    public Wishlist addProduct(Long userId, Long productId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
        return wishlistRepository.findByUser_IdAndProduct_Id(userId, productId)
                .orElseGet(() -> {
                    Wishlist wishlistItem = new Wishlist();
                    wishlistItem.setUser(user);
                    wishlistItem.setProduct(product);
                    wishlistItem.setDateAdded(LocalDateTime.now());
                    return wishlistRepository.save(wishlistItem);
                });
    }

    @Transactional
    public void removeProduct(Long userId, Long productId) {
        requireUser(userId);
        wishlistRepository.findByUser_IdAndProduct_Id(userId, productId)
                .ifPresent(wishlistRepository::delete);
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
    }
}
