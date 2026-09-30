package com.beautyshelf.audit;

import com.beautyshelf.common.api.AdminPageResponse;
import com.beautyshelf.common.api.ApiResponse;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/activity-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAuditLogController {
    private final AdminAuditLogService service;
    public AdminAuditLogController(AdminAuditLogService service) { this.service = service; }
    @GetMapping
    public ApiResponse<AdminPageResponse<AdminAuditLogResponse>> getLogs(
        @RequestParam(required = false) String query, @RequestParam(required = false) String area,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(service.getLogs(query, area, from, to, page, size));
    }
    @GetMapping("/summary")
    public ApiResponse<AdminAuditLogService.AdminAuditLogSummary> summary() { return ApiResponse.ok(service.summary()); }
}
