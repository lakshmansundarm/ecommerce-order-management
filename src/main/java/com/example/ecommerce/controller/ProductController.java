package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ProductRequest;
import com.example.ecommerce.dto.ProductResponse;
import com.example.ecommerce.security.UserPrincipal;
import com.example.ecommerce.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    // Examples:
    //   GET /api/products                          -> page 0, size 20, unsorted
    //   GET /api/products?page=1&size=10            -> page 1, 10 per page
    //   GET /api/products?sort=price,asc             -> sorted by price ascending
    //   GET /api/products?sort=name,desc&size=5      -> sorted by name descending, 5 per page
    @GetMapping
    public ResponseEntity<Page<ProductResponse>> getAllProducts(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(productService.getAllProducts(pageable));
    }

    // Seller-only — just the logged-in seller's own products (for their dashboard).
    @GetMapping("/my")
    public ResponseEntity<List<ProductResponse>> getMyProducts(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(productService.getMyProducts(currentUser.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    // The owning seller comes from the JWT, never from the request body.
    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@AuthenticationPrincipal UserPrincipal currentUser,
                                                          @Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.createProduct(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // Only the owning seller can update their own product (enforced in ProductService).
    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> updateProduct(@AuthenticationPrincipal UserPrincipal currentUser,
                                                          @PathVariable Long id,
                                                          @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(currentUser.getId(), id, request));
    }

    // Only the owning seller can delete their own product (enforced in ProductService).
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @PathVariable Long id) {
        productService.deleteProduct(currentUser.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
