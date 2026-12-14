package com.hundun.server.about;

import com.hundun.server.about.dto.AboutBundle;
import com.hundun.server.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 关于屏公开数据：三段内容只含 visible 项，按 sort_order ASC, id ASC。 */
@RestController
@RequestMapping("/api")
public class AboutController {

    private final AboutService aboutService;

    public AboutController(AboutService aboutService) {
        this.aboutService = aboutService;
    }

    @GetMapping("/about")
    public ApiResponse<AboutBundle> about() {
        return ApiResponse.ok(aboutService.publicBundle());
    }
}
