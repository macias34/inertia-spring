package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class DeferredProps(private val notes: Notes) {
    @GetMapping("/deferred")
    fun show() = Inertia.render("DeferredProps") {
        put(key = "latest", value = lazy { notes.latest() })
        put(key = "statistics", value = deferred { notes.statistics() })
        put(key = "forecast", value = deferred(group = "forecast") { notes.forecast() }.rescue())
    }
}
