package io.github.macias34.inertia.conformance

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.macias34.inertia.ScrollMetadata

private const val DEFAULT_PER_PAGE = 15
private const val DEFAULT_TOTAL = 40

data class StoredUser(val id: Int, val name: String)

data class UsersPage(
    @get:JsonProperty("current_page") val currentPage: Int,
    val data: List<StoredUser>,
    @get:JsonProperty("per_page") val perPage: Int,
    val to: Int?,
    val total: Int,
) {
    fun withNames(names: List<String>): UsersPage =
        copy(data = data.mapIndexed { index, user -> user.copy(name = names.getOrElse(index) { user.name }) })

    fun prefixedWith(prefix: String): UsersPage = copy(data = data.map { it.copy(name = "$prefix ${it.name}") })
}

class UsersPagination(val users: UsersPage, val scroll: ScrollMetadata)

private fun usersOnPage(page: Int, perPage: Int, total: Int, orderByDesc: Boolean): List<StoredUser> {
    val ids = if (orderByDesc) {
        val start = total - (page - 1) * perPage
        val end = maxOf(a = start - perPage + 1, b = 1)
        start downTo end
    } else {
        val start = (page - 1) * perPage + 1
        val end = minOf(a = start + perPage - 1, b = total)
        start..end
    }
    return ids.map { StoredUser(id = it, name = "User $it") }
}

fun paginateUsers(
    page: Int = 1,
    perPage: Int = DEFAULT_PER_PAGE,
    total: Int = DEFAULT_TOTAL,
    orderByDesc: Boolean = false,
    pageName: String = "page",
): UsersPagination {
    val users = usersOnPage(page = page, perPage = perPage, total = total, orderByDesc = orderByDesc)
    val hasMore = usersOnPage(page = page + 1, perPage = perPage, total = total, orderByDesc = orderByDesc).isNotEmpty()

    return UsersPagination(
        users = UsersPage(
            currentPage = page,
            data = users,
            perPage = perPage,
            to = users.lastOrNull()?.id,
            total = total,
        ),
        scroll = ScrollMetadata(
            pageName = pageName,
            previousPage = if (page > 1) page - 1 else null,
            nextPage = if (hasMore) page + 1 else null,
            currentPage = page,
        ),
    )
}
