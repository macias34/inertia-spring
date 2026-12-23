package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam

@Controller
class AllNotes(private val notes: Notes) {
    @GetMapping("/infinite-scroll")
    fun show(@RequestParam(defaultValue = "1") page: Int): ResponseEntity<ByteArray> {
        val found = notes.page(page)

        return Inertia.render("AllNotes") {
            put(key = "notes", value = scroll(value = found, metadata = found.position))
        }
    }
}
