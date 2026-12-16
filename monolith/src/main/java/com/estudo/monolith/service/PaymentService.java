package com.estudo.monolith.service;

import com.estudo.monolith.domain.Payment;
import org.springframework.stereotype.Service;

/** Pagamento simulado (cobranca fake com leve atraso). */
@Service
public class PaymentService {

    public Payment charge(long orderId, java.math.BigDecimal amount) {
        try {
            Thread.sleep(200); // simula latencia da gateway de pagamento
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        // cobranca sempre aprova (estudo)
        return new Payment(orderId, amount, "APPROVED");
    }
}