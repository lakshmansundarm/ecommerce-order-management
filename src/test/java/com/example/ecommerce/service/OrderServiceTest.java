package com.example.ecommerce.service;

import com.example.ecommerce.dto.OrderItemRequest;
import com.example.ecommerce.dto.OrderResponse;
import com.example.ecommerce.dto.PlaceOrderRequest;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.exception.InsufficientStockException;
import com.example.ecommerce.exception.InvalidOrderStateException;
import com.example.ecommerce.exception.OrderAccessDeniedException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OrderService orderService;

    private User testUser;
    private User otherUser;
    private Product testProduct;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .name("Test Customer")
                .email("customer@test.com")
                .role(Role.CUSTOMER)
                .build();

        otherUser = User.builder()
                .id(2L)
                .name("Someone Else")
                .email("other@test.com")
                .role(Role.CUSTOMER)
                .build();

        Category category = Category.builder().id(1L).name("Electronics").build();
        Seller seller = Seller.builder().id(1L).businessName("Test Store").build();

        testProduct = Product.builder()
                .id(1L)
                .name("Wireless Mouse")
                .price(new BigDecimal("899.00"))
                .stockQuantity(50)
                .category(category)
                .seller(seller)
                .build();
    }

    @Test
    void placeOrder_withValidRequest_deductsStockAndCreatesOrder() {
        PlaceOrderRequest request = new PlaceOrderRequest(List.of(new OrderItemRequest(1L, 5)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(100L);
            order.setCreatedAt(java.time.LocalDateTime.now());
            return order;
        });

        OrderResponse response = orderService.placeOrder(1L, request);

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(response.getTotalAmount()).isEqualByComparingTo("4495.00"); // 899 * 5
        assertThat(testProduct.getStockQuantity()).isEqualTo(45); // 50 - 5, deducted in-place

        verify(productRepository).save(testProduct);
        verify(orderRepository).save(any(Order.class));
    }

    @Test
    void placeOrder_withInsufficientStock_throwsExceptionAndDoesNotDeductStock() {
        PlaceOrderRequest request = new PlaceOrderRequest(List.of(new OrderItemRequest(1L, 9999)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct));

        assertThatThrownBy(() -> orderService.placeOrder(1L, request))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Insufficient stock");

        // Critical assertion: stock must be unchanged after a failed order,
        // and no order should ever have been persisted.
        assertThat(testProduct.getStockQuantity()).isEqualTo(50);
        verify(productRepository, never()).save(any(Product.class));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void placeOrder_withInvalidUserId_throwsResourceNotFoundException() {
        PlaceOrderRequest request = new PlaceOrderRequest(List.of(new OrderItemRequest(1L, 1)));

        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.placeOrder(999L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found");
    }

    @Test
    void placeOrder_withInvalidProductId_throwsResourceNotFoundException() {
        PlaceOrderRequest request = new PlaceOrderRequest(List.of(new OrderItemRequest(999L, 1)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.placeOrder(1L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    void getOrderById_whenRequesterIsOwner_succeeds() {
        Order order = Order.builder().id(1L).user(testUser).status(OrderStatus.PLACED)
                .totalAmount(BigDecimal.TEN).orderItems(List.of()).build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        UserPrincipal owner = new UserPrincipal(testUser);
        OrderResponse response = orderService.getOrderById(1L, owner);

        assertThat(response.getUserId()).isEqualTo(1L);
    }

    @Test
    void getOrderById_whenRequesterIsNotOwnerOrAdmin_throwsAccessDenied() {
        Order order = Order.builder().id(1L).user(testUser).status(OrderStatus.PLACED)
                .totalAmount(BigDecimal.TEN).orderItems(List.of()).build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        UserPrincipal notOwner = new UserPrincipal(otherUser);

        assertThatThrownBy(() -> orderService.getOrderById(1L, notOwner))
                .isInstanceOf(OrderAccessDeniedException.class);
    }

    @Test
    void getOrderById_whenRequesterIsAdmin_succeedsEvenIfNotOwner() {
        Order order = Order.builder().id(1L).user(testUser).status(OrderStatus.PLACED)
                .totalAmount(BigDecimal.TEN).orderItems(List.of()).build();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        User admin = User.builder().id(3L).name("Admin").email("admin@test.com").role(Role.ADMIN).build();
        UserPrincipal adminPrincipal = new UserPrincipal(admin);

        OrderResponse response = orderService.getOrderById(1L, adminPrincipal);

        assertThat(response.getId()).isEqualTo(1L);
    }

    @Test
    void updateOrderStatus_validTransition_succeeds() {
        Order order = Order.builder()
                .id(1L)
                .user(testUser)
                .status(OrderStatus.PLACED)
                .totalAmount(BigDecimal.TEN)
                .orderItems(List.of())
                .build();

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenReturn(order);

        OrderResponse response = orderService.updateOrderStatus(1L, OrderStatus.CONFIRMED);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void updateOrderStatus_invalidTransition_throwsException() {
        Order order = Order.builder()
                .id(1L)
                .user(testUser)
                .status(OrderStatus.CONFIRMED)
                .totalAmount(BigDecimal.TEN)
                .orderItems(List.of())
                .build();

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        // CONFIRMED -> DELIVERED is not a legal transition; SHIPPED must happen first.
        assertThatThrownBy(() -> orderService.updateOrderStatus(1L, OrderStatus.DELIVERED))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessageContaining("Cannot transition");

        verify(orderRepository, never()).save(any(Order.class));
    }
}
