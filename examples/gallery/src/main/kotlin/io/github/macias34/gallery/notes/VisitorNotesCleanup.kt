package io.github.macias34.gallery.notes

import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class VisitorNotesCleanup(private val repository: NoteRepository) {
    @Scheduled(initialDelayString = INTERVAL, fixedDelayString = INTERVAL)
    @Transactional
    fun deleteNotesOfVisitors() {
        repository.deleteByAddedByAVisitorTrue()
    }
}

private const val INTERVAL = "\${gallery.visitor-notes.deleted-every}"
