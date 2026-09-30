package com.beautyshelf.ocr;

import com.beautyshelf.common.api.AdminPageResponse;
import com.beautyshelf.common.api.ApiResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/ocr-monitoring")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOcrMonitoringController {
    private final AdminOcrMonitoringService service;

    public AdminOcrMonitoringController(AdminOcrMonitoringService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    public ApiResponse<AdminOcrMonitoringResponse> summary() {
        return ApiResponse.ok(service.summary());
    }

    @GetMapping("/daily")
    public ApiResponse<List<AdminOcrMonitoringResponse.DailyUsage>> daily() {
        return ApiResponse.ok(service.dailyUsage());
    }

    @GetMapping
    public ApiResponse<AdminPageResponse<AdminOcrMonitoringResponse.Log>> logs(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) Long userId
    ) {
        return ApiResponse.ok(AdminOcrMonitoringResponse.page(service.logs(userId, page, size)));
    }

    @GetMapping("/members")
    public ApiResponse<AdminPageResponse<AdminOcrMonitoringResponse.MemberUsage>> members(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(AdminPageResponse.from(service.memberUsage(page, size)));
    }
}
