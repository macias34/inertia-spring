package io.github.macias34.gallery.notes

import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component

@Component
class SampleNotes(
    private val repository: NoteRepository,
    @Value("classpath:/sample-notes.txt") private val file: Resource,
) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        val notes = file.getContentAsString(Charsets.UTF_8).lines().filter { it.isNotBlank() }.map { line ->
            Note(title = line.substringBefore(" | "), body = line.substringAfter(" | "), addedByAVisitor = false)
        }
        repository.saveAll(notes)
    }
}
