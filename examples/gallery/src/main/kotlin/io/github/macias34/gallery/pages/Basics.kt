package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class Basics(private val notes: Notes) {
    @GetMapping("/basics")
    fun show() = Inertia.render("Basics") {
        put(key = "latest", value = notes.latest())
    }
}
