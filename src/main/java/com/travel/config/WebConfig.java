package com.travel.config;

import com.travel.common.AuthInterceptor;
import com.travel.common.CsrfInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web 相关配置：注册拦截器、开放上传目录、声明密码加密器。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    /** BCrypt 密码加密器：注册成 Bean，要用的时候直接注入即可 */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 先登录检查，再 CSRF 检查
        registry.addInterceptor(new AuthInterceptor())
                .addPathPatterns("/api/**");

        // CSRF 只管会改数据的接口；领取令牌的接口本身是 GET，不受影响
        registry.addInterceptor(new CsrfInterceptor())
                .addPathPatterns("/api/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 把项目下的 uploads 目录映射成 /uploads/** 可以访问的图片地址
        String absolute = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**").addResourceLocations(absolute);
    }
}
