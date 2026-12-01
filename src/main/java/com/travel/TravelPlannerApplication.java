package com.travel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 程序入口。
 * 右击本文件 -> Run，或者命令行执行 mvn spring-boot:run 都能启动。
 * 启动后浏览器访问 http://localhost:8080
 */
@SpringBootApplication
public class TravelPlannerApplication {

    public static void main(String[] args) {
        SpringApplication.run(TravelPlannerApplication.class, args);
    }
}
