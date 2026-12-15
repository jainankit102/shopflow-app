package com.shopflow.payment;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shopflow.common.web.ApiException;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;


@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    
    private final PaymentRepository paymentRepository;

    public PaymentController(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @GetMapping("/order/{orderId}")
    public Payment byOrder(@PathVariable String orderId) {
        return paymentRepository.findByOrderId(orderId).orElseThrow(() -> ApiException.notFound("Payment for order ", orderId));
    }
    
}
