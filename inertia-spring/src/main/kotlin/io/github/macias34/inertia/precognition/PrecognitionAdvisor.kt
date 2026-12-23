package io.github.macias34.inertia.precognition

import org.aopalliance.aop.Advice
import org.aopalliance.intercept.MethodInterceptor
import org.aopalliance.intercept.MethodInvocation
import org.springframework.aop.Pointcut
import org.springframework.aop.support.AbstractPointcutAdvisor
import org.springframework.aop.support.ComposablePointcut
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut
import org.springframework.beans.factory.config.BeanDefinition
import org.springframework.context.annotation.Role
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import org.springframework.web.method.HandlerMethod

@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class PrecognitionAdvisor : AbstractPointcutAdvisor() {
    override fun getPointcut(): Pointcut = precognitiveMethods

    override fun getAdvice(): Advice = StopsPrecognitiveRequests
}

private val methodsMarkedPrecognitive = AnnotationMatchingPointcut(null, Precognitive::class.java, true)

private val requestMappingsOfClassesMarkedPrecognitive =
    AnnotationMatchingPointcut(Precognitive::class.java, RequestMapping::class.java, true)

private val precognitiveMethods: Pointcut =
    ComposablePointcut(methodsMarkedPrecognitive).union(requestMappingsOfClassesMarkedPrecognitive)

internal fun HandlerMethod.isPrecognitive(): Boolean =
    precognitiveMethods.classFilter.matches(beanType) && precognitiveMethods.methodMatcher.matches(method, beanType)

private object StopsPrecognitiveRequests : MethodInterceptor {
    override fun invoke(invocation: MethodInvocation): Any? {
        val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
        val requestIsPrecognitive = request?.isPrecognitive == true
        if (requestIsPrecognitive) request.stopPrecognitively()

        return invocation.proceed()
    }
}
