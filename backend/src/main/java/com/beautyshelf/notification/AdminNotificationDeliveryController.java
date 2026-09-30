package com.beautyshelf.notification;

import com.beautyshelf.common.api.AdminPageResponse;
import com.beautyshelf.common.api.ApiResponse;
import java.time.LocalDate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/notification-deliveries")
@PreAuthorize("hasRole('ADMIN')")
public class AdminNotificationDeliveryController {
    private final AdminNotificationDeliveryService service;
    public AdminNotificationDeliveryController(AdminNotificationDeliveryService service) { this.service = service; }
    @GetMapping
    public ApiResponse<AdminPageResponse<AdminNotificationDeliveryResponse>> get(@RequestParam(required = false) String query,
        @RequestParam(required = false) String type, @RequestParam(required = false) String status,
        @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(AdminNotificationDeliveryResponse.page(service.search(query, type, status, from, to, page, size)));
    }
    @GetMapping("/summary")
    public ApiResponse<AdminNotificationDeliveryResponse.Summary> summary() { return ApiResponse.ok(service.summary()); }
}
