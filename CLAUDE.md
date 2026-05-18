# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Architektura

Trzy niezależne moduły Gradle uruchamiane jako osobne kontenery Docker, komunikujące się przez sieć `kor-network`:

```
response  (port 8080) — serwer docelowy: GET /health → delay(200ms) → {"message":"ok"}
request   (port 8081) — proxy: GET /sync i GET /async → wywołuje response/health
tester                — load tester: strzela N requestów do /async, potem N do /sync
```

**Sieć Docker tworzy `response`** (`kor-network: name: kor-network`). `request` i `tester` używają jej jako `external: true` — dlatego `response` musi startować pierwszy.

**Cel projektu:** pomiar i porównanie latencji `/sync` vs `/async` przy różnych limitach CPU/wątków. Nie jest to kod produkcyjny.

## Kluczowe zmienne środowiskowe

| Zmienna | Serwis | Opis |
|---|---|---|
| `KTOR_THREADS` | request, response | liczba wątków Netty (connectionGroup + workerGroup + callGroup) — ustaw równo z limitem `cpus` |
| `RESPONSE_URL` | request | URL serwisu response, domyślnie `http://response:8080` |

## Uruchamianie

```bash
# Kolejność ma znaczenie — response tworzy sieć Docker
cd response && docker-compose up --build -d
cd ../request && docker-compose up --build -d

# Weryfikacja
curl http://localhost:8080/health
curl http://localhost:8081/sync
curl http://localhost:8081/async
```

## Load tester

```bash
cd tester && docker-compose up --build
```

Wyniki zapisywane do `tester/results/results.txt` (volumen Docker). Format: `lp|endpoint|czasms`.

Nadpisanie parametrów:
```bash
docker-compose run --rm tester -async 1000 -sync 1000 -url http://request:8081 -out /results/results.txt
```

Tester nie ma `command:` w docker-compose.yml — domyślne wartości (`-async 100 -sync 100`) są zakodowane w `parseArgs()` w `Main.kt`.

## Tuning zasobów

Edytuj `docker-compose.yml` danego serwisu, zawsze par `cpus` + `KTOR_THREADS`:

```yaml
environment:
  - KTOR_THREADS=4
deploy:
  resources:
    limits:
      cpus: "4.0"
```

**Ważne:** Docker Desktop domyślnie ma 4 CPU w puli. Suma `cpus` wszystkich kontenerów nie powinna przekraczać tego limitu — inaczej kontenery rywalizują o te same rdzenie i wyniki są nieporównywalne (patrz wyniki testu 2 vs 3 w `tester/results/`).

## Mechanizm async vs sync

`/sync` — `fetchHealth()` wywołane bezpośrednio w handlerze (suspend fun, no extra coroutine).

`/async` — `coroutineScope { async { fetchHealth() } }.await()` — spawna osobną coroutine dla każdego requestu. Przy wysokiej współbieżności powoduje efekt schodkowy (batching schedulera) i wyższy tail latency niż `/sync`.

Właściwe użycie `async` to fan-out wielu równoległych wywołań, nie wrappowanie jednej operacji.

## Budowanie lokalne (bez Dockera)

Każdy moduł to osobny projekt Gradle:

```bash
cd request && ./gradlew build
cd response && ./gradlew build
cd tester && ./gradlew build
```

Lokalny `run` testera (response i request muszą działać):
```bash
cd tester && ./gradlew run --args="-async 100 -sync 100 -url http://localhost:8081 -out results.txt"
```
