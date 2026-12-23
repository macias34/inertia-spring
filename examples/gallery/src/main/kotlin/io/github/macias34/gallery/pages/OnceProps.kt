package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable

@Controller
class OnceProps(private val notes: Notes) {
    @GetMapping("/once/{step}")
    fun show(@PathVariable step: Int) = Inertia.render("OnceProps") {
        put(key = "step", value = step)
        put(key = "topics", value = once { notes.topics() })
    }
}
