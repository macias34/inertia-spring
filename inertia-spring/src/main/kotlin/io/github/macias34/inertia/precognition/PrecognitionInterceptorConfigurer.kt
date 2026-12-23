package io.github.macias34.inertia.precognition

import org.springframework.core.Ordered
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

public class PrecognitionInterceptorConfigurer : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(PrecognitionHandlerInterceptor()).order(Ordered.LOWEST_PRECEDENCE)
    }
}
