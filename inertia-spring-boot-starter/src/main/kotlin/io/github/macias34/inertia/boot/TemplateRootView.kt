package io.github.macias34.inertia.boot

import io.github.macias34.inertia.PageHtml
import io.github.macias34.inertia.RootView
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.io.Resource
import java.nio.charset.StandardCharsets

public class TemplateRootView(template: Resource, private val viteTags: String = "") : RootView {
    private val template: String = template.getContentAsString(StandardCharsets.UTF_8)

    override fun render(request: HttpServletRequest, page: PageHtml): String =
        DIRECTIVE.replace(template) { directive ->
            when (directive.value) {
                HEAD -> listOf(viteTags, page.head).filter { it.isNotEmpty() }.joinToString(separator = "\n")
                else -> page.body()
            }
        }

    private companion object {
        const val HEAD = "@inertiaHead"
        const val STANDS_ALONE = """(?![\w./-])"""
        val DIRECTIVE = Regex("""\B(?:$HEAD|@inertia)$STANDS_ALONE""")
    }
}
