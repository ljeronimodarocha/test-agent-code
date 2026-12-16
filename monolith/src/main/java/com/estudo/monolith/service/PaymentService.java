package com.estudo.monolith.service;

import com.estudo.monolith.domain.Payment;
import com.estudo.monolith.repo.PaymentRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/** Pagamento simulado (cobranca fake persistida em payments). */
@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;

    public PaymentService(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    public Payment charge(long orderId, BigDecimal amount) {
        try {
            Thread.sleep(200); // simula latencia da gateway de pagamento
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        // cobranca sempre aprova (estudo)
        return paymentRepository.save(new Payment(orderId, amount, "APPROVED"));
    }
}