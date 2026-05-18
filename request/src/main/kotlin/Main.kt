import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotiation
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation as ServerContentNegotiation
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(val message: String)

val responseUrl = System.getenv("RESPONSE_URL") ?: "http://localhost:8080"

val httpClient = HttpClient(CIO) {
    install(ClientContentNegotiation) { json() }
    engine {
        maxConnectionsCount = 1000
        requestTimeout = 2000
    }
}

suspend fun fetchHealth(): HealthResponse =
    httpClient.get("$responseUrl/health").body()

fun main() {
    val threads = System.getenv("KTOR_THREADS")?.toInt()
        ?: Runtime.getRuntime().availableProcessors()

    embeddedServer(Netty, port = 8081, configure = {
        connectionGroupSize = threads
        workerGroupSize = threads
        callGroupSize = threads
    }) {
        install(ServerContentNegotiation) { json() }
        routing {
            get("/sync") {
                val result = fetchHealth()
                call.respond(result)
            }
            get("/async") {
                val result = coroutineScope {
                    async { fetchHealth() }
                }.await()
                call.respond(result)
            }
        }
    }.start(wait = true)
}
