package com.github.acer20246.resourceflow.config;

import com.github.acer20246.resourceflow.common.filter.TraceIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Locale;

/**
 * Web 层通用配置：注册 TraceId 过滤器，并统一处理枚举类型的请求参数绑定。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    /**
     * 注册链路追踪过滤器，覆盖所有请求路径。
     *
     * @return 过滤器注册对象，执行顺序早于 Spring Security，确保 401/403 响应也携带 TraceId
     */
    @Bean
    public FilterRegistrationBean<TraceIdFilter>  traceIdFilter() {
        FilterRegistrationBean<TraceIdFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new TraceIdFilter());
        registrationBean.addUrlPatterns("/*");
        // 必须早于 Spring Security 过滤器链（order = -100），否则 401/403 响应拿不到 traceId
        registrationBean.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registrationBean;
    }

    /**
     * 注册大小写不敏感的枚举参数转换器。
     *
     * @param registry Spring MVC 的格式化与转换器注册表
     */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverterFactory(new CaseInsensitiveEnumConverterFactory());
    }

    /**
     * 统一枚举入参绑定：去除首尾空白并按大写匹配，空串视为 null。
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class CaseInsensitiveEnumConverterFactory implements ConverterFactory<String, Enum> {
        @Override
        public <T extends Enum> Converter<String, T> getConverter(Class<T> targetType) {
            return source -> {
                if (source == null || source.isBlank()) {
                    return null;
                }
                return (T) Enum.valueOf(targetType, source.trim().toUpperCase(Locale.ROOT));
            };
        }
    }
}
