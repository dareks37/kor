import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(val message: String)

fun main() {
    val threads = System.getenv("KTOR_THREADS")?.toInt()
        ?: Runtime.getRuntime().availableProcessors()

    embeddedServer(Netty, port = 8080, configure = {
        connectionGroupSize = threads
        workerGroupSize = threads
        callGroupSize = threads
    }) {
        install(ContentNegotiation) { json() }
        routing {
            get("/health") {
                delay(200)
                call.respond(HealthResponse("ok"))
            }
        }
    }.start(wait = true)
}
