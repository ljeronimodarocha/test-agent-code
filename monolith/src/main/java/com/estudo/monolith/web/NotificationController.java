package com.estudo.monolith.web;

import com.estudo.monolith.service.NotificationService;
import com.estudo.monolith.service.NotificationService.NotificationView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Historico de notificacoes (Fase 3 / Task 05): delega ao notification-service
 * via gRPC ListNotifications. Protegido pelo AuthFilter (/notifications).
 */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationView> list(@RequestParam(defaultValue = "0") int limit) {
        return notificationService.list(limit);
    }
}