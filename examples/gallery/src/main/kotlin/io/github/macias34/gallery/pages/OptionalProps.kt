package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class OptionalProps(private val notes: Notes) {
    @GetMapping("/optional")
    fun show() = Inertia.render("OptionalProps") {
        put(key = "count", value = lazy { notes.count() })
        put(key = "longest", value = optional { notes.longest() })
    }
}
