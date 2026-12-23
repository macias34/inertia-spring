package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.precognition.Precognitive
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody

data class Invitation(
    @field:Size(min = 3, message = "Use at least 3 letters.")
    @field:Size(max = 40, message = "Keep it under 40 characters.")
    val name: String,
    @field:NotBlank(message = "Where should we write?")
    @field:Email(message = "This is not an email address.")
    @field:Size(max = 80, message = "Keep it under 80 characters.")
    val email: String,
)

@Controller
class LiveValidation(private val notes: Notes) {
    @GetMapping("/live-validation")
    fun show() = Inertia.render("LiveValidation") {
        put(key = "count", value = notes.count())
    }

    @Precognitive
    @PostMapping("/live-validation")
    fun invite(@Valid @RequestBody invitation: Invitation): String {
        notes.save(title = "Invite ${invitation.name}", body = "Write to ${invitation.email}.")
        Inertia.flash(key = "message", value = "Invited ${invitation.name}")
        return "redirect:/live-validation"
    }
}
