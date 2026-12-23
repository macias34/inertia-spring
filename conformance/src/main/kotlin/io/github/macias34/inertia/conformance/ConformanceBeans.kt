package io.github.macias34.inertia.conformance

import io.github.macias34.inertia.InertiaConfig
import io.github.macias34.inertia.RootView
import io.github.macias34.inertia.SsrGateway
import io.github.macias34.inertia.conformance.routes.Deployment
import io.github.macias34.inertia.conformance.routes.DynamicArrayInputsController
import io.github.macias34.inertia.conformance.routes.OptimisticSessions
import org.springframework.beans.factory.BeanRegistrarDsl
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.core.Ordered
import org.springframework.web.filter.UrlHandlerFilter

class ConformanceBeans :
    BeanRegistrarDsl({
        registerBean(name = "testApp") { TestApp.fromEnvironment() }
        registerBean(name = "deployment") { Deployment() }
        registerBean(name = "optimisticSessions") { OptimisticSessions() }
        registerBean(name = "assetVersion") { AssetVersion(deployment = bean()) }
        registerBean<RootView>(name = "inertiaRootView") { TestAppRootView(bean<TestApp>().dist) }
        registerBean<SsrGateway>(name = "inertiaSsrGateway") { TestAppSsrGateway(bean<TestApp>().packageName) }
        registerBean(name = "inertiaConfig") {
            InertiaConfig(
                rootView = bean(),
                version = bean<AssetVersion>()::of,
                url = ::pageUrlOf,
                ssr = bean(),
                jsonMapper = bean(),
                validator = bean(),
            )
        }
        registerBean(name = "trailingSlashFilter") {
            FilterRegistrationBean(UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build()).apply {
                order = Ordered.HIGHEST_PRECEDENCE
            }
        }
        registerBean(name = "dynamicArrayInputsController") { DynamicArrayInputsController() }
        registerBean(name = "conformanceRoutes") {
            conformanceRoutes(testApp = bean(), deployment = bean(), optimisticSessions = bean())
        }
    })
