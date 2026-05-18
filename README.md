# kor — Kotlin latency playground

Kotlin odpowiednik projektu [gor](../gor) — trzy małe serwisy do eksperymentowania z opóźnieniami HTTP, coroutines i limitami zasobów Dockera.

```
request/   — HTTP proxy z endpointami /sync i /async (Ktor + coroutines)
response/  — proste API zwracające {"message":"ok"} z opóźnieniem 200ms
tester/    — load tester strzelający concurrent requestami i logujący wyniki
```

## Odpowiedniki Go → Kotlin

| Go | Kotlin |
|----|--------|
| goroutine (`go func()`) | coroutine (`launch { }` / `async { }`) |
| channel | `Deferred` / `CompletableDeferred` |
| `sync.WaitGroup` | `coroutineScope { jobs.joinAll() }` |
| `sync/atomic` | `AtomicLong` |
| `sync.Mutex` | `kotlinx.coroutines.sync.Mutex` |
| `GOMAXPROCS` | `KTOR_THREADS` (Netty worker threads) |
| `net/http` | Ktor (Netty engine) |

## Wymagania

- [Docker Desktop](https://www.docker.com/products/docker-desktop/)
- [JDK 21+](https://adoptium.net/) + [Gradle 8+](https://gradle.org/) (tylko do lokalnego uruchomienia testera)

## 1. Uruchom serwisy

Oba serwisy komunikują się przez wspólną sieć Docker.

**Najpierw `response`** (tworzy sieć):

```bash
cd response
docker-compose up --build -d
```

**Potem `request`:**

```bash
cd ../request
docker-compose up --build -d
```

Weryfikacja:

```bash
curl http://localhost:8080/health   # serwis response
curl http://localhost:8081/sync     # request → response (synchronicznie)
curl http://localhost:8081/async    # request → response (przez coroutine)
```

Oba endpointy zwracają:

```json
{"message": "ok"}
```

## 2. Uruchom load tester

```bash
cd tester
docker-compose up --build
```

Wyniki trafiają do `tester/results/results.txt` (zamontowany volumen).

### Zmiana liczby requestów

Edytuj `command:` w `docker-compose.yml` lub nadpisz przy uruchomieniu:

```bash
docker-compose run --rm tester -async 1000 -sync 1000 -url http://request:8081 -out /results/results.txt
```

### Opcje

| Flaga | Domyślnie | Opis |
|-------|-----------|------|
| `-async` | 100 | liczba requestów do `/async` |
| `-sync` | 100 | liczba requestów do `/sync` |
| `-url` | `http://request:8081` | bazowy URL serwisu request |
| `-out` | `/results/results.txt` | plik wynikowy |

### Format wyników

```
1|/async|208ms
2|/async|211ms
3|/sync|205ms
...
```

`l.p. | endpoint | czas_odpowiedzi`

## 3. Tuning limitów zasobów

Edytuj `docker-compose.yml` w katalogu każdego serwisu:

```yaml
# response/docker-compose.yml
environment:
  - KTOR_THREADS=5      # liczba wątków Netty = odpowiednik GOMAXPROCS
deploy:
  resources:
    limits:
      cpus: "5.0"
      memory: 512M
```

```yaml
# request/docker-compose.yml
environment:
  - KTOR_THREADS=3
deploy:
  resources:
    limits:
      cpus: "3.0"
      memory: 512M
```

Po edycji przebuduj:

```bash
docker-compose up --build -d
```

> **Tip:** Ustaw `KTOR_THREADS` równo z limitem `cpus`. Docker Desktop domyślnie eksponuje do 4 CPU — zwiększ w **Settings → Resources → CPU**.

## 4. Co obserwować

- `/sync` wywołuje `fetchHealth()` bezpośrednio w handlerze (suspend fun, sekwencyjnie)
- `/async` opakowuje to samo wywołanie w `async { }.await()` — spawna nową coroutine

Przy wysokiej współbieżności (1000+ requestów):

- `/async` pokazuje **efekt schodkowy** — coroutines kończą się partiami przez presję schedulera
- `/sync` ma **ciaśniejszy, bardziej przewidywalny** rozkład latencji
- Dodanie CPU do `response` redukuje tail latency dla obu endpointów
- Dodanie CPU/RAM do `request` bez skalowania `response` zwiększa tail latency — `response` staje się bottleneckiem

## 5. Zatrzymaj wszystko

```bash
cd response && docker-compose down
cd ../request && docker-compose down
```
