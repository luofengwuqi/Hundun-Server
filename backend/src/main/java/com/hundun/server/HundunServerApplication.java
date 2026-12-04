package com.hundun.server;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan({
        "com.hundun.server.user",
        "com.hundun.server.service",
        "com.hundun.server.auth"
})
public class HundunServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(HundunServerApplication.class, args);
    }
}
