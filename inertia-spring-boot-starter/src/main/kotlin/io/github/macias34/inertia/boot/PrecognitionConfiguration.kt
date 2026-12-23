package io.github.macias34.inertia.boot

import io.github.macias34.inertia.precognition.PrecognitionAdvisor
import io.github.macias34.inertia.precognition.PrecognitionExceptionResolver
import io.github.macias34.inertia.precognition.PrecognitionFilter
import io.github.macias34.inertia.precognition.PrecognitionInterceptorConfigurer
import io.github.macias34.inertia.precognition.PrecognitiveControllersCheck
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.config.BeanDefinition
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Role
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping

@Configuration(proxyBeanMethods = false)
public class PrecognitionConfiguration {
    @Bean
    @ConditionalOnMissingBean(name = ["precognitionFilter"])
    public fun precognitionFilter(): FilterRegistrationBean<PrecognitionFilter> =
        FilterRegistrationBean(PrecognitionFilter()).apply {
            addUrlPatterns("/*")
            order = PrecognitionFilter.ORDER
        }

    @Bean
    @ConditionalOnMissingBean(PrecognitionExceptionResolver::class)
    public fun precognitionExceptionResolver(): PrecognitionExceptionResolver = PrecognitionExceptionResolver()

    @Bean
    @ConditionalOnMissingBean(PrecognitionInterceptorConfigurer::class)
    public fun precognitionInterceptorConfigurer(): PrecognitionInterceptorConfigurer =
        PrecognitionInterceptorConfigurer()

    @Bean
    @ConditionalOnMissingBean(PrecognitiveControllersCheck::class)
    public fun precognitiveControllersCheck(
        handlerMappings: ObjectProvider<RequestMappingHandlerMapping>,
    ): PrecognitiveControllersCheck = PrecognitiveControllersCheck(handlerMappings)

    public companion object {
        @JvmStatic
        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        @ConditionalOnMissingBean(PrecognitionAdvisor::class)
        public fun precognitionAdvisor(): PrecognitionAdvisor = PrecognitionAdvisor()
    }
}
