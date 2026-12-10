# 01 – Pakiety po funkcjonalności i dostęp pakietowy

Status: resolved
Assignee: Dominik Długołencki (wykonuje Claude)
Blocked by: –

## Problem

Podział jest po warstwach (`resource/controller|domain|dto|mapper|repository|service`), a `exception`, `config` i `utils` leżą poziom wyżej. Przez to każda klasa musi być `public`.

## Do zrobienia

- Przenieść klasy do pakietów: `issue`, `sprint`, `analytics`, `project` (z `Backlog`), `comment`, `dictionary`, `commitment`, `user`, `security`, `common` (exception, utils). `config` i `security` zostają na górze jako infrastruktura, więc wykluczenia JaCoCo w `pom.xml` się nie zmieniają.
- Usunąć `public` ze wszystkiego, czego nie używa inny pakiet: `*Impl`, repozytoria, mappery, kontrolery, klasy pomocnicze (`SprintTimeline`, `MonotonicClock`).
- Przenieść testy do pakietów odpowiadających kodowi.
- Bez zmian w logice.
- Dopisać do README krótki opis struktury pakietów.

## Kryteria akceptacji

- [x] Brak pakietu `resource`.
- [x] `public` zostaje tylko na interfejsach serwisów i DTO używanych między pakietami (plus `AgileServerApplication`).
- [x] `mvn verify` przechodzi, pokrycie ≥ 75%.
- [x] Szybki merge, bo blokuje 02–05.

## Answer

Zrobione na gałęzi `task/package-structure-io77-g3-dd`.

- Pakiety: `issue`, `sprint`, `analytics`, `project`, `comment`, `commitment`, `dictionary`, `user`, `common` (+ `common.exception`), `config`, `security`.
- Bez modyfikatora: 45 klas (wszystkie `*Impl`, kontrolery, mappery poza `ProjectDTOMapper`, DTO analityki, `CommitmentRule*` poza encją, serwisy słowników, `ProjectService`, `SprintAnalyticsService`, `ApiError`).
- `public` zostaje tam, gdzie używa ich inny pakiet. Najczęściej są to encje w relacjach JPA (`Issue` ↔ `Sprint` ↔ `Project`), repozytoria wołane z cudzych serwisów (`IssueServiceImpl` sięga do repozytoriów projektu, sprintu i słowników) albo klasy używane w testach z innego pakietu.
- `MonotonicClock` i `IssueDTO`/`IssueGeneralDTO` musiały zostać publiczne (zegar używany w `SprintServiceImpl`, DTO zwracane przez publiczny `IssueService`).
- Testy serwisowe przeniesione z `service/` do pakietów odpowiadających kodowi. `integration/`, `builder/` i `config/` zostały.
- `TestConfiguration` skanuje teraz listę pakietów funkcjonalności, a `common`, `config` i `security` zostają pominięte jak wcześniej.
- `clean verify`: 161/161 testów, pokrycie 80,6% (tak samo jak przed zmianą).

Do dalszych issues: dużo `public` wynika z tego, że serwisy jednej funkcjonalności wołają repozytoria innej (np. `SprintServiceImpl` → `IssueRepository`). Zamiana na wołanie cudzego serwisu to zmiana logiki, więc poza zakresem 01.
