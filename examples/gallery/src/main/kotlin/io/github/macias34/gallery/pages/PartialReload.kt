package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import java.time.LocalTime

@Controller
class PartialReload(private val notes: Notes) {
    @GetMapping("/partial-reload")
    fun show() = Inertia.render("PartialReload") {
        put(key = "latest", value = lazy { notes.latest() })
        put(key = "count", value = lazy { notes.count() })
        put(key = "serverTime", value = always { LocalTime.now() })
    }
}
