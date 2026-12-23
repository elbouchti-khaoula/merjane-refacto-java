package com.nimbleways.springboilerplate.services.implementations;

import com.nimbleways.springboilerplate.entities.Order;
import com.nimbleways.springboilerplate.entities.Product;
import com.nimbleways.springboilerplate.repositories.OrderRepository;
import com.nimbleways.springboilerplate.repositories.ProductRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        ProductService productService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }

    public Long processOrder(Long orderId) {
        Order order = orderRepository.findById(orderId).get();
        for (Product product : order.getItems()) {
            processProduct(product);
        }
        return order.getId();
    }

    private void processProduct(Product product) {
        switch (product.getType()) {
            case "NORMAL" -> processNormal(product);
            case "SEASONAL" -> processSeasonal(product);
            case "EXPIRABLE" -> processExpirable(product);
            default -> {
            }
        }
    }

    private void processNormal(Product product) {
        if (product.getAvailable() > 0) {
            decrementStock(product);
        } else if (product.getLeadTime() > 0) {
            productService.notifyDelay(product.getLeadTime(), product);
        }
    }

    private void processSeasonal(Product product) {
        LocalDate today = LocalDate.now();
        boolean inSeason = today.isAfter(product.getSeasonStartDate())
                && today.isBefore(product.getSeasonEndDate());

        if (inSeason && product.getAvailable() > 0) {
            decrementStock(product);
        } else {
            productService.handleSeasonalProduct(product);
        }
    }

    private void processExpirable(Product product) {
        if (product.getAvailable() > 0 && product.getExpiryDate().isAfter(LocalDate.now())) {
            decrementStock(product);
        } else {
            productService.handleExpiredProduct(product);
        }
    }

    private void decrementStock(Product product) {
        product.setAvailable(product.getAvailable() - 1);
        productRepository.save(product);
    }

}