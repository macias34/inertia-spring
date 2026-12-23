package io.github.macias34.gallery.notes

import org.springframework.stereotype.Service

@Service
class CurrentUser {
    fun load() = User(name = "Ada Lovelace")
}

class User(val name: String)
