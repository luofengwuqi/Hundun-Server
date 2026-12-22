package com.hundun.server.admin;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HostMonitorController {

    private final HostMonitorService monitor;

    public HostMonitorController(HostMonitorService monitor) {
        this.monitor = monitor;
    }

    @GetMapping("/api/admin/host-monitor")
    public ApiResponse<Map<String, HostMonitorService.Sample>> read() {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(monitor.read());
    }
}
