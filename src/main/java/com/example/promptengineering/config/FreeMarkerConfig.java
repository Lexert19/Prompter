package com.example.promptengineering.config;

import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.CacheControl;
import org.springframework.util.ClassUtils;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewResolverRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.VersionResourceResolver;
import org.springframework.web.servlet.view.freemarker.FreeMarkerConfigurer;
import org.springframework.web.servlet.view.freemarker.FreeMarkerViewResolver;

@Configuration
public class FreeMarkerConfig implements WebMvcConfigurer {
    @Value("${spring.freemarker.cache:true}")
    private boolean cacheEnabled;

    @Value("${spring.freemarker.settings.template_update_delay:3600}")
    private String cacheDelay;

    @Override
    public void configureViewResolvers(ViewResolverRegistry registry) {
        registry.freeMarker();
    }

    private static final boolean DEVTOOLS_PRESENT =
            ClassUtils.isPresent(
                    "org.springframework.boot.devtools.restart.Restarter", null);

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        ResourceHandlerRegistration reg = registry
                .addResourceHandler("/static/**")
                .addResourceLocations("classpath:/static/");

        if (DEVTOOLS_PRESENT) {
            reg.setCacheControl(CacheControl.noStore())
                    .resourceChain(false);
        } else {
            reg.setCacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic())
                    .resourceChain(true)
                    .addResolver(new VersionResourceResolver()
                            .addContentVersionStrategy("/**"));
        }
    }

    @Bean
    public FreeMarkerConfigurer freeMarkerConfigurer() {
        FreeMarkerConfigurer configure = new FreeMarkerConfigurer();
        configure.setTemplateLoaderPath("classpath:/templates");
        configure.setDefaultEncoding("UTF-8");

        Properties settings = new Properties();

        if (cacheEnabled) {
            settings.setProperty("template_update_delay", cacheDelay);
            settings.setProperty("cache_storage", "strong:100");
        } else {
            settings.setProperty("template_update_delay", "0");
        }

        configure.setFreemarkerSettings(settings);
        return configure;
    }

    @Autowired
    public void configureFreeMarkerViewResolver(FreeMarkerViewResolver resolver) {
        resolver.setContentType("text/html;charset=UTF-8");
        resolver.setSuffix(".ftl");
        resolver.setCache(cacheEnabled);
    }
}
