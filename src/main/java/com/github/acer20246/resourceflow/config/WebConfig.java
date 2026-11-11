package com.github.acer20246.resourceflow.config;

import com.github.acer20246.resourceflow.common.filter.TraceIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
//处理traceId的过滤器注册
public class WebConfig {
    @Bean
    public FilterRegistrationBean<TraceIdFilter>  traceIdFilter() {
        FilterRegistrationBean<TraceIdFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new TraceIdFilter());
        registrationBean.addUrlPatterns("/*");
        // 必须早于 Spring Security 过滤器链（order = -100），否则 401/403 响应拿不到 traceId
        registrationBean.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registrationBean;
    }
}
