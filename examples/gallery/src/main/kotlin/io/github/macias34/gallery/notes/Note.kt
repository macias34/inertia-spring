package io.github.macias34.gallery.notes

import com.fasterxml.jackson.annotation.JsonIgnore
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

@Entity
class Note(
    var title: String,
    var body: String,
    @get:JsonIgnore var addedByAVisitor: Boolean,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)
