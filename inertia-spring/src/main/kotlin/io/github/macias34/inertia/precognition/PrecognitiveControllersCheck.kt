package io.github.macias34.inertia.precognition

import org.springframework.beans.factory.SmartInitializingSingleton
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.validation.annotation.Validated
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping

public class PrecognitiveControllersCheck(private val handlerMappings: Iterable<RequestMappingHandlerMapping>) :
    SmartInitializingSingleton {
    override fun afterSingletonsInstantiated() {
        val validatedAfterTheStop = handlerMappings
            .flatMap { handlerMapping -> handlerMapping.handlerMethods.values }
            .firstOrNull { handler -> handler.isPrecognitive() && handler.isInAValidatedClass() }

        check(validatedAfterTheStop == null) {
            "@Validated on ${validatedAfterTheStop?.beanType?.simpleName} makes Spring check its parameters after " +
                "@Precognitive has stopped the request, so invalid input would get a 204. Remove @Validated from " +
                "the class: Spring MVC checks the constraints of a controller's parameters without it"
        }
    }
}

private fun HandlerMethod.isInAValidatedClass(): Boolean =
    AnnotatedElementUtils.hasAnnotation(beanType, Validated::class.java)
