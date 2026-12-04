package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void trimsOptionalCatalogFiltersAndDelegatesSearch() {
        List<Product> products = List.of(new Product());
        when(productRepository.searchCatalog("Borse", "Canvas", 10.0, 100.0)).thenReturn(products);

        assertEquals(products, productService.searchCatalog(" Borse ", " Canvas ", 10.0, 100.0));

        verify(productRepository).searchCatalog("Borse", "Canvas", 10.0, 100.0);
    }

    @Test
    void rejectsAnInvalidPriceRange() {
        assertThrows(IllegalArgumentException.class,
                () -> productService.searchCatalog(null, null, 50.0, 10.0));
    }
}
