package com.example.ecommerce.service;

import com.example.ecommerce.dto.*;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.exception.InsufficientStockException;
import com.example.ecommerce.exception.InvalidOrderStateException;
import com.example.ecommerce.exception.OrderAccessDeniedException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    /**
     * Places an order for the given (authenticated) user id. The user id
     * comes from the JWT via the controller — never trusted from the
     * request body — so a customer can only ever place an order as
     * themselves.
     *
     * Validates every product/quantity pair, checks stock availability,
     * deducts inventory, and persists the Order with its OrderItems. The
     * whole thing runs in one transaction — if anything fails partway
     * through (e.g. item 3 of 5 has insufficient stock), everything rolls
     * back, so we never end up with half-deducted stock or an order
     * missing items.
     */
    @Transactional
    public OrderResponse placeOrder(Long userId, PlaceOrderRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        Order order = Order.builder()
                .user(user)
                .status(OrderStatus.PLACED)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Product not found with id: " + itemRequest.getProductId()));

            int requestedQty = itemRequest.getQuantity();
            if (product.getStockQuantity() < requestedQty) {
                throw new InsufficientStockException(
                        "Insufficient stock for product '" + product.getName() + "'. "
                                + "Requested: " + requestedQty + ", available: " + product.getStockQuantity());
            }

            // Deduct inventory now, inside the same transaction as order creation.
            product.setStockQuantity(product.getStockQuantity() - requestedQty);
            productRepository.save(product);

            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(requestedQty)
                    .priceAtPurchase(product.getPrice())
                    .build();
            order.addOrderItem(orderItem);

            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(requestedQty)));
        }

        order.setTotalAmount(total);
        Order saved = orderRepository.save(order);
        return toResponse(saved);
    }

    /**
     * Returns a single order, but only if the requester owns it or is an
     * ADMIN. Anyone else gets a 403, even though the order itself exists —
     * this is a data-level rule that a URL pattern alone can't express.
     */
    public OrderResponse getOrderById(Long id, UserPrincipal currentUser) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        boolean isOwner = order.getUser().getId().equals(currentUser.getId());
        if (!isOwner && !currentUser.isAdmin()) {
            throw new OrderAccessDeniedException("You do not have permission to view this order");
        }

        return toResponse(order);
    }

    /** Admin-only — full list across every user, enforced at the URL level in SecurityConfig. */
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /** Returns only the authenticated user's own orders. */
    public List<OrderResponse> getMyOrders(Long userId) {
        return orderRepository.findByUserId(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Transitions an order to a new status, enforcing the state machine
     * rules defined on OrderStatus itself (see OrderStatus.canTransitionTo).
     * E.g. rejects SHIPPED -> PLACED, or any transition out of DELIVERED
     * or CANCELLED, since those are terminal states.
     */
    @Transactional
    public OrderResponse updateOrderStatus(Long id, OrderStatus newStatus) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        OrderStatus currentStatus = order.getStatus();
        if (!currentStatus.canTransitionTo(newStatus)) {
            throw new InvalidOrderStateException(
                    "Cannot transition order from " + currentStatus + " to " + newStatus);
        }

        order.setStatus(newStatus);
        Order updated = orderRepository.save(order);
        return toResponse(updated);
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getOrderItems().stream()
                .map(item -> OrderItemResponse.builder()
                        .productId(item.getProduct().getId())
                        .productName(item.getProduct().getName())
                        .quantity(item.getQuantity())
                        .priceAtPurchase(item.getPriceAtPurchase())
                        .subtotal(item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())))
                        .build())
                .toList();

        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUser().getId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .items(itemResponses)
                .build();
    }
}
