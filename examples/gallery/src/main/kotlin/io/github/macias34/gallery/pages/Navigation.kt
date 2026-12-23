package io.github.macias34.gallery.pages

import io.github.macias34.gallery.notes.CurrentUser
import io.github.macias34.gallery.notes.Notes
import io.github.macias34.inertia.Inertia
import io.github.macias34.inertia.boot.InertiaShare
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable

@Configuration
class SharedProps {
    @Bean
    fun userOnEveryPage(user: CurrentUser) = InertiaShare {
        put(key = "user", value = lazy { user.load() })
    }
}

@Controller
class Navigation(private val notes: Notes) {
    @GetMapping("/navigation/{id}")
    fun show(@PathVariable id: Long) = Inertia.render("Navigation") {
        put(key = "note", value = notes.find(id))
    }
}
