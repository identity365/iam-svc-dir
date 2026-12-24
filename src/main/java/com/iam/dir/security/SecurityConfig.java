package com.iam.dir.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ServiceKeyProperties.class)
class SecurityConfig {

	@Bean
	FilterRegistrationBean<ServiceKeyFilter> serviceKeyFilter(ServiceKeyProperties properties) {
		FilterRegistrationBean<ServiceKeyFilter> registration = new FilterRegistrationBean<>(
				new ServiceKeyFilter(properties.serviceKey()));
		registration.addUrlPatterns("/internal/*");
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
		return registration;
	}

}
