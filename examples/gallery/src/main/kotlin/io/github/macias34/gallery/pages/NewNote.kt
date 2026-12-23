package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody

data class NoteForm(
    @field:NotBlank(message = "Give the note a title.")
    @field:Size(max = 40, message = "Keep it under 40 characters.")
    val title: String,
    @field:NotBlank(message = "Write something in the note.")
    @field:Size(max = 200, message = "Keep it under 200 characters.")
    val body: String,
)

@Controller
class NewNote(private val notes: Notes) {
    @GetMapping("/form")
    fun show() = Inertia.render("NewNote") {
        put(key = "count", value = notes.count())
    }

    @PostMapping("/form")
    fun save(@Valid @RequestBody form: NoteForm): String {
        val note = notes.save(title = form.title, body = form.body)
        Inertia.flash(key = "message", value = "Saved as note ${note.id}")
        return "redirect:/form"
    }
}
