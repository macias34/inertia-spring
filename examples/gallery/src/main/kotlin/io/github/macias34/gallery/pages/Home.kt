package io.github.macias34.gallery.pages

import io.github.macias34.inertia.Inertia
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class Home {
    @GetMapping("/")
    fun show() = Inertia.render("Home")
}
