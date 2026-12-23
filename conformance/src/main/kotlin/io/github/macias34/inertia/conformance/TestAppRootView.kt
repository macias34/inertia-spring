package io.github.macias34.inertia.conformance

import io.github.macias34.inertia.PageHtml
import io.github.macias34.inertia.PropsBuilder
import io.github.macias34.inertia.RootView
import io.github.macias34.inertia.inertia
import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import java.io.File

private enum class Template(val file: String, val headAttributeMarker: String, val placeholder: String) {
    Classic(file = "index.html", headAttributeMarker = "{{ headAttribute }}", placeholder = "'{{ placeholder }}'"),
    PlainTitle(file = "index.html", headAttributeMarker = " {{ headAttribute }}", placeholder = "'{{ placeholder }}'"),
    Unified(
        file = "index-unified.html",
        headAttributeMarker = "{{ headAttribute }}",
        placeholder = "{{ placeholder }}",
    ),
    Auto(file = "index-auto.html", headAttributeMarker = "{{ headAttribute }}", placeholder = "{{ placeholder }}"),
}

enum class SsrServer { Main, Auto }

private class Shell(val template: Template, val headAttribute: String, val ssrServer: SsrServer? = null)

private val initialPageScript = Regex("""<script>\s*window\.initialPage = '\{\{ placeholder }}'\s*</script>""")

private const val EMPTY_ROOT_ELEMENT = """<div id="app"></div>"""

private const val SHELL_ATTRIBUTE = "io.github.macias34.inertia.conformance.shell"

private val classicShell = Shell(template = Template.Classic, headAttribute = "data-inertia")

private fun headAttributeOfAScriptTagPage(component: String): String =
    if (component == "Head/Dataset") "data-inertia" else "inertia"

private val HttpServletRequest.shell: Shell?
    get() = getAttribute(SHELL_ATTRIBUTE) as? Shell

class TestAppRootView(testAppDist: File) : RootView {
    private val templates = Template.entries.associateWith { File(testAppDist, it.file).readText() }

    override fun render(request: HttpServletRequest, page: PageHtml): String {
        val shell = request.shell ?: classicShell
        val template = templates.getValue(shell.template)
            .replaceFirst(oldValue = shell.template.headAttributeMarker, newValue = shell.headAttribute)
        val html = if (shell.ssrServer == null) {
            template.replaceFirst(oldValue = shell.template.placeholder, newValue = page.json)
        } else {
            initialPageScript.replaceFirst(input = template, replacement = Regex.escapeReplacement(page.head))
                .replaceFirst(oldValue = EMPTY_ROOT_ELEMENT, newValue = page.body())
        }

        val asksForTheDefaultNonce = request.query()["nonce"].textOrNull() == "default"
        return if (asksForTheDefaultNonce) {
            html.replaceFirst(oldValue = "<script>", newValue = """<script nonce="test-default-nonce">""")
        } else {
            html
        }
    }
}

private fun ServerRequest.renderIn(shell: Shell, component: String, props: PropsBuilder.() -> Unit): ServerResponse {
    servletRequest().setAttribute(SHELL_ATTRIBUTE, shell)
    return inertia(component = component, props = props)
}

fun ServerRequest.renderWithPlainTitle(component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse =
    renderIn(shell = Shell(template = Template.PlainTitle, headAttribute = ""), component = component, props = props)

fun ServerRequest.renderUnified(component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse = renderIn(
    shell = Shell(template = Template.Unified, headAttribute = headAttributeOfAScriptTagPage(component)),
    component = component,
    props = props,
)

fun ServerRequest.renderAuto(component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse = renderIn(
    shell = Shell(template = Template.Auto, headAttribute = headAttributeOfAScriptTagPage(component)),
    component = component,
    props = props,
)

val HttpServletRequest.ssrServerOfThePage: SsrServer?
    get() = shell?.ssrServer

fun ServerRequest.renderSsr(component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse = renderIn(
    shell = Shell(template = Template.Classic, headAttribute = "data-inertia", ssrServer = SsrServer.Main),
    component = component,
    props = props,
)

fun ServerRequest.renderSsrAuto(component: String, props: PropsBuilder.() -> Unit = {}): ServerResponse = renderIn(
    shell = Shell(template = Template.Classic, headAttribute = "inertia", ssrServer = SsrServer.Auto),
    component = component,
    props = props,
)
