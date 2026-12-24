package com.hundun.server.admin;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.service.ServiceEntryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HostMonitorController {

    private final HostMonitorService monitor;
    private final ServiceEntryService entries;

    public HostMonitorController(HostMonitorService monitor, ServiceEntryService entries) {
        this.monitor = monitor;
        this.entries = entries;
    }

    @GetMapping("/api/admin/host-monitor")
    public ApiResponse<Map<String, HostMonitorService.Sample>> read() {
        entries.requireHostMonitorAccess(CurrentUser.require());
        return ApiResponse.ok(monitor.read());
    }
}
