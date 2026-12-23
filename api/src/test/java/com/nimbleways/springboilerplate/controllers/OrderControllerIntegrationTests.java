package com.nimbleways.springboilerplate.controllers;

import com.nimbleways.springboilerplate.entities.Order;
import com.nimbleways.springboilerplate.entities.Product;
import com.nimbleways.springboilerplate.repositories.OrderRepository;
import com.nimbleways.springboilerplate.repositories.ProductRepository;
import com.nimbleways.springboilerplate.services.implementations.NotificationService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Specify the controller class you want to test
// This indicates to spring boot to only load UsersController into the context
// Which allows a better performance and needs to do less mocks
@SpringBootTest
@AutoConfigureMockMvc
public class OrderControllerIntegrationTests {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationService notificationService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    public void processOrderShouldReturn() throws Exception {
        List<Product> allProducts = createProducts();
        Set<Product> orderItems = new HashSet<Product>(allProducts);
        Order order = createOrder(orderItems);
        productRepository.saveAll(allProducts);
        order = orderRepository.save(order);
        mockMvc.perform(post("/orders/{orderId}/processOrder", order.getId())
                        .contentType("application/json"))
                .andExpect(status().isOk());
        Order resultOrder = orderRepository.findById(order.getId()).get();
        Assertions.assertEquals(resultOrder.getId(), order.getId());
    }

    private static Order createOrder(Set<Product> products) {
        Order order = new Order();
        order.setItems(products);
        return order;
    }

    private static List<Product> createProducts() {
        List<Product> products = new ArrayList<>();
        products.add(new Product(null, 15, 30, "NORMAL", "USB Cable", null, null, null));
        products.add(new Product(null, 10, 0, "NORMAL", "USB Dongle", null, null, null));
        products.add(new Product(null, 15, 30, "EXPIRABLE", "Butter", LocalDate.now().plusDays(26), null,
                null));
        products.add(new Product(null, 90, 6, "EXPIRABLE", "Milk", LocalDate.now().minusDays(2), null, null));
        products.add(new Product(null, 15, 30, "SEASONAL", "Watermelon", null, LocalDate.now().minusDays(2),
                LocalDate.now().plusDays(58)));
        products.add(new Product(null, 15, 30, "SEASONAL", "Grapes", null, LocalDate.now().plusDays(180),
                LocalDate.now().plusDays(240)));
        return products;
    }

    private int process(Product product) throws Exception {
        productRepository.save(product);
        Order order = orderRepository.save(createOrder(Set.of(product)));
        mockMvc.perform(post("/orders/{orderId}/processOrder", order.getId()))
                .andExpect(status().isOk());
        return productRepository.findById(product.getId()).get().getAvailable();
    }

    @Test
    public void normalInStock() throws Exception {
        Assertions.assertEquals(29, process(new Product(null, 15, 30, "NORMAL", "A", null, null, null)));
    }

    @Test
    public void normalOutOfStock() throws Exception {
        Assertions.assertEquals(0, process(new Product(null, 10, 0, "NORMAL", "B", null, null, null)));
        verify(notificationService).sendDelayNotification(10, "B");
    }

    @Test
    public void expirableValid() throws Exception {
        Assertions.assertEquals(4, process(new Product(null, 1, 5, "EXPIRABLE", "C",
                LocalDate.now().plusDays(2), null, null)));
    }

    @Test
    public void expirableToday() throws Exception {
        LocalDate today = LocalDate.now();
        Assertions.assertEquals(0, process(new Product(null, 1, 5, "EXPIRABLE", "D", today, null, null)));
        verify(notificationService).sendExpirationNotification("D", today);
    }

    @Test
    public void seasonalInSeason() throws Exception {
        Assertions.assertEquals(4, process(new Product(null, 1, 5, "SEASONAL", "E", null,
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(60))));
    }

    @Test
    public void seasonalNotStarted() throws Exception {
        Assertions.assertEquals(5, process(new Product(null, 1, 5, "SEASONAL", "F", null,
                LocalDate.now().plusDays(10), LocalDate.now().plusDays(60))));
        verify(notificationService).sendOutOfStockNotification("F");
    }

    @Test
    public void seasonalDelayAfterSeason() throws Exception {
        Assertions.assertEquals(0, process(new Product(null, 30, 5, "SEASONAL", "G", null,
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(5))));
        verify(notificationService).sendOutOfStockNotification("G");
    }

    @Test
    public void seasonalOutOfStockInSeason() throws Exception {
        Assertions.assertEquals(0, process(new Product(null, 1, 0, "SEASONAL", "H", null,
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(60))));
        verify(notificationService).sendDelayNotification(1, "H");
    }

    @Test
    public void normalOutOfStockWithoutLeadTime() throws Exception {
        Assertions.assertEquals(0, process(new Product(null, 0, 0, "NORMAL", "I", null, null, null)));
        verifyNoInteractions(notificationService);
    }

    @Test
    public void expirableWithoutStock() throws Exception {
        LocalDate date = LocalDate.now().plusDays(2);
        process(new Product(null, 1, 0, "EXPIRABLE", "J", date, null, null));
        verify(notificationService).sendExpirationNotification("J", date);
    }

    @Test
    public void unknownTypeIsIgnored() throws Exception {
        Assertions.assertEquals(5, process(new Product(null, 1, 5, "OTHER", "K", null, null, null)));
        verifyNoInteractions(notificationService);
    }

    @Test
    public void seasonStartingTodayIsNotSoldYet() throws Exception {
        Assertions.assertEquals(5, process(new Product(null, 1, 5, "SEASONAL", "L", null,
                LocalDate.now(), LocalDate.now().plusDays(60))));
        verify(notificationService).sendDelayNotification(1, "L");
    }

    @Test
    public void seasonEndingTodayIsUnavailable() throws Exception {
        Assertions.assertEquals(0, process(new Product(null, 1, 5, "SEASONAL", "M", null,
                LocalDate.now().minusDays(10), LocalDate.now())));
        verify(notificationService).sendOutOfStockNotification("M");
    }
}
