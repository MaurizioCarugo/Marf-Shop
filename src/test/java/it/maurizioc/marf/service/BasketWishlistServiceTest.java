package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.maurizioc.marf.model.Basket;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.model.Wishlist;
import it.maurizioc.marf.repository.BasketRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.repository.WishlistRepository;

@ExtendWith(MockitoExtension.class)
class BasketWishlistServiceTest {

    @Mock
    private BasketRepository basketRepository;

    @Mock
    private WishlistRepository wishlistRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private BasketService basketService;

    @InjectMocks
    private WishlistService wishlistService;

    @Test
    void addingBasketProductIncrementsExistingQuantity() {
        User user = new User();
        Product product = new Product();
        Basket basket = new Basket();
        basket.setQuantity(2);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product));
        when(basketRepository.findByUser_IdAndProduct_Id(1L, 2L)).thenReturn(Optional.of(basket));
        when(basketRepository.save(basket)).thenReturn(basket);

        Basket saved = basketService.addProduct(1L, 2L, 3);

        assertEquals(5, saved.getQuantity());
        verify(basketRepository).save(basket);
    }

    @Test
    void addingExistingWishlistProductDoesNotCreateDuplicate() {
        User user = new User();
        Product product = new Product();
        Wishlist wishlist = new Wishlist();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product));
        when(wishlistRepository.findByUser_IdAndProduct_Id(1L, 2L)).thenReturn(Optional.of(wishlist));

        assertEquals(wishlist, wishlistService.addProduct(1L, 2L));

        verify(wishlistRepository).findByUser_IdAndProduct_Id(1L, 2L);
        verify(wishlistRepository, never()).save(any());
        verifyNoInteractions(basketRepository);
    }
}
