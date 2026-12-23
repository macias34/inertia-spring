package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.inertiaWithoutSsr
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class ServerSideRendering(private val notes: Notes) {
    @GetMapping("/ssr")
    fun show() = page()

    @GetMapping("/ssr/browser")
    fun showWithoutNode(request: HttpServletRequest): ResponseEntity<ByteArray> {
        request.inertiaWithoutSsr()
        return page()
    }

    private fun page() = Inertia.render("ServerSideRendering") {
        put(key = "latest", value = notes.latest())
    }
}
