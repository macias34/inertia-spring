package io.github.macias34.inertia.conformance

import io.github.macias34.inertia.conformance.routes.Deployment
import io.github.macias34.inertia.conformance.routes.OptimisticSessions
import io.github.macias34.inertia.conformance.routes.apiRoutes
import io.github.macias34.inertia.conformance.routes.asyncVisitsRoutes
import io.github.macias34.inertia.conformance.routes.autoRoutes
import io.github.macias34.inertia.conformance.routes.bigIntRoutes
import io.github.macias34.inertia.conformance.routes.catchAllRoutes
import io.github.macias34.inertia.conformance.routes.clientSideVisitRoutes
import io.github.macias34.inertia.conformance.routes.deferredPropsRoutes
import io.github.macias34.inertia.conformance.routes.dumpRoutes
import io.github.macias34.inertia.conformance.routes.errorRoutes
import io.github.macias34.inertia.conformance.routes.eventsRoutes
import io.github.macias34.inertia.conformance.routes.flashRoutes
import io.github.macias34.inertia.conformance.routes.formComponentRoutes
import io.github.macias34.inertia.conformance.routes.formHelperRoutes
import io.github.macias34.inertia.conformance.routes.headRoutes
import io.github.macias34.inertia.conformance.routes.historyRoutes
import io.github.macias34.inertia.conformance.routes.homeRoutes
import io.github.macias34.inertia.conformance.routes.infiniteScrollRoutes
import io.github.macias34.inertia.conformance.routes.instantVisitRoutes
import io.github.macias34.inertia.conformance.routes.layoutRoutes
import io.github.macias34.inertia.conformance.routes.linksRoutes
import io.github.macias34.inertia.conformance.routes.mergePropsRoutes
import io.github.macias34.inertia.conformance.routes.nestedPropsRoutes
import io.github.macias34.inertia.conformance.routes.nonInertiaRoutes
import io.github.macias34.inertia.conformance.routes.oncePropsRoutes
import io.github.macias34.inertia.conformance.routes.optimisticRoutes
import io.github.macias34.inertia.conformance.routes.pollRoutes
import io.github.macias34.inertia.conformance.routes.precognitionRoutes
import io.github.macias34.inertia.conformance.routes.prefetchRoutes
import io.github.macias34.inertia.conformance.routes.preserveEqualPropsRoutes
import io.github.macias34.inertia.conformance.routes.preserveFragmentRoutes
import io.github.macias34.inertia.conformance.routes.progressRoutes
import io.github.macias34.inertia.conformance.routes.queryVisitsRoutes
import io.github.macias34.inertia.conformance.routes.redirectRoutes
import io.github.macias34.inertia.conformance.routes.reloadRoutes
import io.github.macias34.inertia.conformance.routes.rememberRoutes
import io.github.macias34.inertia.conformance.routes.ssrRoutes
import io.github.macias34.inertia.conformance.routes.unifiedRoutes
import io.github.macias34.inertia.conformance.routes.usePageRoutes
import io.github.macias34.inertia.conformance.routes.usePropRoutes
import io.github.macias34.inertia.conformance.routes.visitsRoutes
import io.github.macias34.inertia.conformance.routes.whenVisibleRoutes
import org.springframework.core.io.FileSystemResource
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router

fun conformanceRoutes(
    testApp: TestApp,
    deployment: Deployment,
    optimisticSessions: OptimisticSessions,
): RouterFunction<ServerResponse> = router {
    resources(path = "/assets/**", location = FileSystemResource(testApp.dist.resolve("assets").path + "/"))
    add(nonInertiaRoutes())
    add(ssrRoutes())
    add(unifiedRoutes())
    add(autoRoutes())
    add(homeRoutes())
    add(linksRoutes())
    add(clientSideVisitRoutes())
    add(instantVisitRoutes())
    add(visitsRoutes())
    add(rememberRoutes())
    add(formHelperRoutes())
    add(dumpRoutes())
    add(layoutRoutes())
    add(eventsRoutes())
    add(pollRoutes())
    add(prefetchRoutes())
    add(historyRoutes(deployment))
    add(progressRoutes())
    add(asyncVisitsRoutes())
    add(preserveEqualPropsRoutes())
    add(redirectRoutes())
    add(errorRoutes())
    add(formComponentRoutes(optimisticSessions))
    add(reloadRoutes())
    add(apiRoutes())
    add(optimisticRoutes(optimisticSessions))
    add(usePageRoutes())
    add(deferredPropsRoutes())
    add(usePropRoutes())
    add(whenVisibleRoutes())
    add(mergePropsRoutes())
    add(infiniteScrollRoutes())
    add(queryVisitsRoutes())
    add(headRoutes())
    add(oncePropsRoutes())
    add(bigIntRoutes())
    add(flashRoutes())
    add(nestedPropsRoutes())
    add(preserveFragmentRoutes())
    add(precognitionRoutes())
    add(catchAllRoutes())
}
