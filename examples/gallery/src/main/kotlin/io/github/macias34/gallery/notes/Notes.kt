package io.github.macias34.gallery.notes

import io.github.macias34.gallery.server.ServerLog
import io.github.macias34.inertia.ScrollMetadata
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.time.LocalTime

@Service
class Notes(private val repository: NoteRepository, private val server: ServerLog) {
    fun latest(): Latest = server.runs("notes.latest()") {
        Latest(notes = repository.findTop5ByOrderByIdDesc(), loadedAt = LocalTime.now())
    }

    fun count(): Count = server.runs("notes.count()") {
        Count(total = repository.count(), countedAt = LocalTime.now())
    }

    fun find(id: Long): Note = server.runs("notes.find($id)") {
        repository.findByIdOrNull(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
    }

    fun page(number: Int): NotesPage = server.runs("notes.page($number)") {
        val newestFirst = Sort.by(Sort.Direction.DESC, "id")
        val found = repository.findAll(PageRequest.of(number - 1, NOTES_PER_PAGE, newestFirst))

        NotesPage(
            data = found.content,
            total = found.totalElements,
            position = ScrollMetadata(
                pageName = "page",
                previousPage = if (found.hasPrevious()) number - 1 else null,
                nextPage = if (found.hasNext()) number + 1 else null,
                currentPage = number,
            ),
        )
    }

    fun longest(): Note = server.runs("notes.longest()") {
        repository.findAll().maxBy { it.body.length }
    }

    fun statistics(): Statistics = server.runs("notes.statistics()") {
        takesAWhile()
        val words = repository.findAll().flatMap { it.body.split(' ') }

        Statistics(words = words.size, longestWord = words.maxBy { it.length }.trimEnd('.', ','))
    }

    fun forecast(): Int = server.runs("notes.forecast()") {
        error("The forecast service is down")
    }

    fun topics(): List<String> = server.runs("notes.topics()") {
        takesAWhile()
        listOf("Home", "Work", "Travel", "Books", "Garden")
    }

    fun save(title: String, body: String): Note = server.runs("notes.save()") {
        repository.save(Note(title = title, body = body, addedByAVisitor = true))
    }

    private fun takesAWhile() {
        Thread.sleep(SLOW_QUERY_MILLISECONDS)
    }
}

class Latest(val notes: List<Note>, val loadedAt: LocalTime)

class Count(val total: Long, val countedAt: LocalTime)

class NotesPage(val data: List<Note>, val total: Long, val position: ScrollMetadata)

class Statistics(val words: Int, val longestWord: String)

private const val NOTES_PER_PAGE = 8

private const val SLOW_QUERY_MILLISECONDS = 1200L
