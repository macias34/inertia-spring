package io.github.macias34.gallery

import org.springframework.context.annotation.Configuration
import org.springframework.http.CacheControl
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.time.Duration

@Configuration
class BuiltFiles : WebMvcConfigurer {
    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        val theirNamesChangeWithTheirContent = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()

        registry.addResourceHandler("/build/assets/**")
            .addResourceLocations("classpath:/static/build/assets/")
            .setCacheControl(theirNamesChangeWithTheirContent)
    }
}
