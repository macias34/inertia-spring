package io.github.macias34.inertia

import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.fasterxml.jackson.annotation.JsonTypeName
import io.kotest.matchers.collections.shouldNotContain
import jakarta.servlet.Filter
import jakarta.servlet.ServletException
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.AnnotationConfigUtils
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.mock.web.MockServletContext
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.RequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.support.GenericWebApplicationContext
import org.springframework.web.servlet.DispatcherServlet
import org.springframework.web.servlet.FlashMapManager
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.servlet.config.annotation.DelegatingWebMvcConfiguration
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.router
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.net.URI
import java.util.TreeMap
import java.util.function.Supplier
import kotlin.time.Clock
import kotlin.time.Instant

data class User(val name: String)

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
sealed interface Shape

@JsonTypeName("circle")
data class Circle(val radius: Int) : Shape

interface Titled {
    val title: String
}

data class TitledNote(override val title: String, val body: String) : Titled

fun aTitled(): Titled = TitledNote(title = "A", body = "B")

val bodyOnlyRootView = RootView { _, page -> page.body() }

class Sent(
    val method: HttpMethod = HttpMethod.GET,
    val path: String = "/",
    val headers: Map<String, String> = emptyMap(),
    val json: String? = null,
    val contentType: String? = null,
    val body: ByteArray? = null,
    val cookies: Map<String, String> = emptyMap(),
)

class ReceivedResponse(
    val status: HttpStatusCode,
    val headers: Map<String, List<String>>,
    val contentType: MediaType?,
    val body: String,
    val sessionWasStarted: Boolean,
) {
    val page: ObjectNode get() = json(body) as ObjectNode

    val pageInHtml: ObjectNode get() = json(scriptContent) as ObjectNode

    private val scriptContent: String get() = body.substringAfter(
        "type=\"application/json\">",
    ).substringBefore("</script>")

    val varyTokens: List<String>
        get() = headers[HttpHeaders.VARY].orEmpty()
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun header(name: String): String? = headers[name]?.firstOrNull()
}

class Visitor(private val mockMvc: MockMvc, private val session: MockHttpSession?) {
    fun send(sent: Sent): ReceivedResponse {
        try {
            val result = mockMvc.perform(requestOf(sent)).andReturn()
            val answered =
                if (result.request.isAsyncStarted) mockMvc.perform(asyncDispatch(result)).andReturn() else result

            return answered.received()
        } finally {
            RequestContextHolder.resetRequestAttributes()
        }
    }

    fun get(path: String = "/", headers: Map<String, String> = emptyMap()): ReceivedResponse =
        send(Sent(path = path, headers = headers))

    fun post(path: String, headers: Map<String, String> = emptyMap(), json: String? = null): ReceivedResponse =
        send(Sent(method = HttpMethod.POST, path = path, headers = headers, json = json))

    private fun requestOf(sent: Sent): RequestBuilder {
        val request = MockMvcRequestBuilders.request(sent.method, sent.path)
        sent.headers.forEach { (name, value) -> request.header(name, value) }
        sent.json?.let { json ->
            request.contentType(MediaType.APPLICATION_JSON)
            request.content(json)
        }
        sent.contentType?.let { request.contentType(it) }
        sent.body?.let { request.content(it) }
        sent.cookies.forEach { (name, value) -> request.cookie(Cookie(name, value)) }
        session?.let { request.session(it) }
        return request
    }
}

private fun MvcResult.received(): ReceivedResponse {
    val headers = TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER)
    response.headerNames.forEach { name -> headers[name] = response.getHeaders(name).toList() }

    return ReceivedResponse(
        status = HttpStatusCode.valueOf(response.status),
        headers = headers,
        contentType = response.contentType?.let(MediaType::parseMediaType),
        body = response.getContentAsString(Charsets.UTF_8),
        sessionWasStarted = request.getSession(false) != null,
    )
}

fun <T> inertiaApp(
    config: InertiaConfig = InertiaConfig(rootView = bodyOnlyRootView),
    routes: RouterFunction<ServerResponse>? = null,
    controllers: List<Any> = emptyList(),
    resolvers: List<HandlerExceptionResolver> = emptyList(),
    filtersBefore: List<Filter> = emptyList(),
    filtersAfter: List<Filter> = emptyList(),
    registersInertiaFilter: Boolean = true,
    keepsASession: Boolean = false,
    flashMapManager: FlashMapManager? = null,
    beans: GenericWebApplicationContext.() -> Unit = {},
    visit: Visitor.() -> T,
): T {
    val context = webApplicationContextOf(
        routes = routes,
        controllers = controllers,
        resolvers = resolvers,
        flashMapManager = flashMapManager,
        beans = beans,
    )
    val inertiaFilters = if (registersInertiaFilter) listOf(InertiaFilter(config)) else emptyList()
    val filters = filtersBefore + inertiaFilters + filtersAfter
    val mockMvc = MockMvcBuilders.webAppContextSetup(context)
        .addFilters<DefaultMockMvcBuilder>(*filters.toTypedArray())
        .build()
    val session = if (keepsASession) MockHttpSession() else null

    return context.use { Visitor(mockMvc = mockMvc, session = session).visit() }
}

fun redirectTo(location: String): ServerResponse =
    ServerResponse.status(HttpStatus.FOUND).location(URI.create(location)).build()

class FailedAnswer(val exception: Throwable, val status: HttpStatusCode, val location: String?)

fun failedAnswerOf(routes: RouterFunction<ServerResponse>, sent: Sent): FailedAnswer {
    val failures = mutableListOf<FailedAnswer>()
    val recordsTheFailure = Filter { request, response, chain ->
        try {
            chain.doFilter(request, response)
        } catch (failure: ServletException) {
            val answer = response as HttpServletResponse
            failures += FailedAnswer(
                exception = generateSequence<Throwable>(failure) { it.cause }.last(),
                status = HttpStatusCode.valueOf(answer.status),
                location = answer.getHeader(HttpHeaders.LOCATION),
            )
        }
    }

    inertiaApp(routes = routes, filtersBefore = listOf(recordsTheFailure), keepsASession = true) { send(sent) }

    return failures.single()
}

private fun webApplicationContextOf(
    routes: RouterFunction<ServerResponse>?,
    controllers: List<Any>,
    resolvers: List<HandlerExceptionResolver>,
    flashMapManager: FlashMapManager?,
    beans: GenericWebApplicationContext.() -> Unit,
): GenericWebApplicationContext {
    val context = GenericWebApplicationContext(MockServletContext())
    AnnotationConfigUtils.registerAnnotationConfigProcessors(context)
    context.registerBean(DelegatingWebMvcConfiguration::class.java, Supplier { DelegatingWebMvcConfiguration() })
    routes?.let { context.registerBean("routes", RouterFunction::class.java, Supplier { it }) }
    controllers.forEach { controller -> context.registerBean(controller.javaClass, Supplier { controller }) }
    resolvers.forEach { resolver -> context.registerBean(resolver.javaClass, Supplier { resolver }) }
    flashMapManager?.let { manager ->
        val bean = Supplier { manager }
        context.registerBean(DispatcherServlet.FLASH_MAP_MANAGER_BEAN_NAME, FlashMapManager::class.java, bean)
    }
    context.beans()
    context.refresh()
    return context
}

val inertiaVisit: Map<String, String> = mapOf("X-Inertia" to "true")

val inertiaVisitOverXhr: Map<String, String> = inertiaVisit + ("X-Requested-With" to "XMLHttpRequest")

fun holdingOnceProps(keys: String): Map<String, String> = mapOf("X-Inertia-Except-Once-Props" to keys)

fun partialReload(
    component: String,
    only: String? = null,
    except: String? = null,
    reset: String? = null,
): Map<String, String> = inertiaVisit + listOfNotNull(
    "X-Inertia-Partial-Component" to component,
    only?.let { "X-Inertia-Partial-Data" to it },
    except?.let { "X-Inertia-Partial-Except" to it },
    reset?.let { "X-Inertia-Reset" to it },
)

const val COMPONENT = "TestComponent"

fun testComponentPage(
    config: InertiaConfig = InertiaConfig(rootView = bodyOnlyRootView),
    headers: Map<String, String> = emptyMap(),
    props: PropsBuilder.() -> Unit,
): ReceivedResponse = inertiaApp(
    config = config,
    routes = router { GET("/") { request -> request.inertia(component = COMPONENT, props = props) } },
    visit = { get(path = "/", headers = headers) },
)

fun pageOnFirstVisit(props: PropsBuilder.() -> Unit): ObjectNode = testComponentPage(props = props).pageInHtml

fun pageOnInertiaVisit(props: PropsBuilder.() -> Unit): ObjectNode =
    testComponentPage(headers = inertiaVisit, props = props).page

fun pageOnPartialReload(
    component: String = COMPONENT,
    only: String? = null,
    except: String? = null,
    reset: String? = null,
    props: PropsBuilder.() -> Unit,
): ObjectNode = testComponentPage(
    headers = partialReload(component = component, only = only, except = except, reset = reset),
    props = props,
).page

fun pageWithAUser(
    component: String = "User/Edit",
    headers: Map<String, String> = emptyMap(),
    props: PropsBuilder.() -> Unit,
): ReceivedResponse = inertiaApp(
    config = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
    routes = router {
        GET("/user/123") { request ->
            request.inertia(component = component) {
                put(key = "user", value = mapOf("name" to "Jonathan"))
                props()
            }
        }
    },
    visit = { get(path = "/user/123", headers = headers) },
)

fun userEditPage(
    config: InertiaConfig = InertiaConfig(rootView = bodyOnlyRootView, version = { "123" }),
    headers: Map<String, String> = emptyMap(),
    beforeRendering: ServerRequest.() -> Unit = {},
    props: PropsBuilder.() -> Unit,
): ReceivedResponse = inertiaApp(
    config = config,
    routes = router {
        GET("/user/123") { request ->
            request.beforeRendering()
            request.inertia(component = "User/Edit", props = props)
        }
    },
    visit = { get(path = "/user/123", headers = mapOf("X-Inertia-Version" to "123") + headers) },
)

val noon: Instant = Instant.parse("2026-12-06T12:00:00Z")

fun clockStoppedAt(instant: Instant): Clock = object : Clock {
    override fun now(): Instant = instant
}

fun pageOnFirstVisitAtNoon(props: PropsBuilder.() -> Unit): ObjectNode = testComponentPage(
    config = InertiaConfig(rootView = bodyOnlyRootView, clock = clockStoppedAt(noon)),
    props = props,
).pageInHtml

fun refusalWhenPutting(putProp: PropsBuilder.() -> Unit): JsonNode = pageOnFirstVisit {
    val refusal = runCatching { putProp() }.exceptionOrNull() as? IllegalArgumentException
    put(key = "refusal", value = refusal?.message)
}.at("/props/refusal")

class LoadedProps {
    val names: MutableList<String> = mutableListOf()

    fun <T> track(name: String, value: T): T {
        names += name
        return value
    }
}

fun MediaType.withoutParameters(): MediaType = MediaType(type, subtype)

private val testJsonMapper: JsonMapper = JsonMapper.builder().build()

fun json(text: String): JsonNode = testJsonMapper.readTree(text)

infix fun JsonNode.shouldNotContainKey(key: String) {
    propertyNames() shouldNotContain key
}
