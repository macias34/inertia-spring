package io.github.macias34.inertia.conformance

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

private const val WARM_UP_ROUNDS = 50

private fun HttpRequest.Builder.asInertiaVisit(): HttpRequest.Builder = header("X-Inertia", "true")

private fun warmUpRequests(testApp: TestApp): List<HttpRequest> {
    val origin = "http://localhost:${testApp.port}"
    val firstAsset = testApp.dist.resolve("assets").list()?.minOrNull()
    return listOfNotNull(
        HttpRequest.newBuilder(URI.create("$origin/")).build(),
        HttpRequest.newBuilder(URI.create("$origin/")).asInertiaVisit().build(),
        HttpRequest.newBuilder(URI.create("$origin/dump/get?a%5B%5D=b&c%5Bd%5D=e")).asInertiaVisit().build(),
        HttpRequest.newBuilder(URI.create("$origin/dump/post"))
            .asInertiaVisit()
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("""{"foo":"bar"}"""))
            .build(),
        HttpRequest.newBuilder(URI.create("$origin/redirect"))
            .asInertiaVisit()
            .POST(HttpRequest.BodyPublishers.noBody())
            .build(),
        firstAsset?.let { HttpRequest.newBuilder(URI.create("$origin/assets/$it")).build() },
    )
}

fun warmUp(testApp: TestApp) {
    val client = HttpClient.newHttpClient()
    val requests = warmUpRequests(testApp)
    repeat(WARM_UP_ROUNDS) {
        requests.forEach { request -> client.send(request, HttpResponse.BodyHandlers.discarding()) }
    }
}
