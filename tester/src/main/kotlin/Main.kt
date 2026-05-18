import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.atomic.AtomicLong

fun parseArgs(args: Array<String>): Map<String, String> {
    val defaults = mutableMapOf(
        "async" to "100",
        "sync" to "100",
        "url" to "http://localhost:8081",
        "out" to "results.txt"
    )
    var i = 0
    while (i < args.size) {
        val key = args[i].trimStart('-')
        if (i + 1 < args.size && key in defaults) {
            defaults[key] = args[++i]
        }
        i++
    }
    return defaults
}

suspend fun runRequests(
    endpoint: String,
    count: Int,
    baseUrl: String,
    file: File,
    mutex: Mutex,
    counter: AtomicLong,
    client: HttpClient
) = coroutineScope {
    // launch N coroutines — odpowiednik goroutine per request + WaitGroup z Go
    val jobs = (1..count).map {
        launch(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val lp = counter.incrementAndGet()
            try {
                client.get("$baseUrl$endpoint")
                val elapsed = System.currentTimeMillis() - start
                mutex.withLock { file.appendText("$lp|$endpoint|${elapsed}ms\n") }
            } catch (e: Exception) {
                mutex.withLock { file.appendText("$lp|$endpoint|ERROR: ${e.message}\n") }
            }
        }
    }
    jobs.joinAll()
}

fun main(args: Array<String>) = runBlocking {
    val params = parseArgs(args)
    val asyncCount = params["async"]!!.toInt()
    val syncCount = params["sync"]!!.toInt()
    val baseUrl = params["url"]!!
    val outputFile = File(params["out"]!!)
    outputFile.writeText("")

    val client = HttpClient(CIO) {
        engine { maxConnectionsCount = 2000 }
    }
    val mutex = Mutex()
    val counter = AtomicLong(0)

    println("Odpytuję /async $asyncCount razy...")
    runRequests("/async", asyncCount, baseUrl, outputFile, mutex, counter, client)

    println("Odpytuję /sync $syncCount razy...")
    runRequests("/sync", syncCount, baseUrl, outputFile, mutex, counter, client)

    println("Gotowe. Wyniki zapisane w ${outputFile.name}")
    client.close()
}
