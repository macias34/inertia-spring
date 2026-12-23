package io.github.macias34.gallery.notes

import org.springframework.data.jpa.repository.JpaRepository

interface NoteRepository : JpaRepository<Note, Long> {
    fun findTop5ByOrderByIdDesc(): List<Note>

    fun deleteByAddedByAVisitorTrue()
}
