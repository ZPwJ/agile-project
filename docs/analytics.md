# Analityka sprintów — ustalenia domenowe i kontrakt API

Zespół i1s-7_2-g2. Dokument jest wspólną specyfikacją dla WF-1…WF-7: raport, wykresy, porównanie i CSV liczą metryki według tych samych reguł. Opisuje zachowanie zaimplementowane w pakiecie `io.github.student.agile.analytics` (issues #133–#148). Zmiana reguły wymaga zmiany tego dokumentu w tym samym Pull Requeście.

## 1. Definicje

| Pojęcie | Ustalenie |
|---|---|
| Stan końcowy | Wyłącznie `DONE` (`IssueStatusID.DONE`, id 5). `DONE` jest nieodwracalny. |
| Jednostka estymacji | Story points, `Issue.estimation` (`Integer`). W API: `"unit": "STORY_POINTS"`. |
| Brak estymacji | Zadanie liczy się w liczbie zadań i wnosi 0 pkt. Wartość ujemna też jest liczona jako 0. |
| Velocity | Suma estymacji zadań ukończonych w sprincie. |
| Stan sprintu | `PLANNED` (`active=false`, `isDone=false`), `ACTIVE` (`active=true`), `FINISHED` (`isDone=true`). |

## 2. Cykl życia sprintu i historia danych (#135, #136)

### 2.1. Dziennik zdarzeń

Źródłem prawdy dla sprintów `ACTIVE` i `FINISHED` jest dziennik zdarzeń `SprintEvent`.

| Pole | Znaczenie |
|---|---|
| `sprintId`, `issueId` | Zwykłe liczby, bez kluczy obcych, aby historia przetrwała usunięcie zadania. |
| `type` | Rodzaj zdarzenia (tabela niżej). |
| `estimation` | Estymacja zadania obowiązująca od tego zdarzenia (może być `null`). |
| `occurredAt` | Znacznik czasu w UTC. |

| Typ | Kiedy powstaje |
|---|---|
| `ADDED` | Przy starcie sprintu dla każdego zadania; przy dodaniu zadania do aktywnego sprintu. |
| `REMOVED` | Usunięcie zadania z aktywnego sprintu lub usunięcie samego zadania. |
| `ESTIMATION_CHANGED` | Zmiana estymacji zadania w aktywnym sprincie. |
| `COMPLETED` | Przejście zadania do `DONE`. |
| `STATUS_CHANGED` | Pozostałe zmiany statusu. Nie wpływa na metryki. |

- Zdarzenia są przetwarzane w kolejności `occurredAt`, a przy remisie `id`.
- Planowanie przed startem sprintu nie tworzy zdarzeń.
- Zadanie, które już w chwili dodania ma status `DONE`, dostaje `ADDED` i `COMPLETED` z tym samym znacznikiem.

### 2.2. Start i zamknięcie sprintu

**Start** (`PATCH /api/sprint/start/{id}`):

- `startDate` jest ustawiane na faktyczny moment startu, także gdy wcześniej wpisano datę planowaną (zmiana względem obecnego zachowania).
- Dla każdego zadania sprintu powstaje `ADDED` z `occurredAt` równym `startDate`. To **zakres początkowy**. Obie wartości muszą być identyczne po zapisie do bazy (przyciąć do milisekund przed zapisem).
- Edycja aktywnego sprintu (`PUT /api/sprint`) nie zmienia `startDate`; przesłana wartość jest ignorowana, pozostałe pola są aktualizowane.

**Zamknięcie** (`PATCH /api/sprint/project/{id}/stop`):

- Ustawiane są `endDate` (nowe pole), `active=false`, `isDone=true`. Sprint **nie jest usuwany** (zmiana względem obecnego zachowania).
- Zadania ukończone pozostają przypisane do sprintu.
- Zadania nieukończone wracają do backlogu (`sprint=null`, status `TO_DO`), tak jak dziś. Nie powstaje zdarzenie `REMOVED`, więc w raporcie zamkniętego sprintu liczą się jako nieukończone.

**Po zamknięciu** sprint nie jest edytowalny ani usuwalny (409). Dodanie i usuwanie zadań oraz ponowny start też są odrzucane (409).

Usunięcie sprintu `PLANNED` lub `ACTIVE` działa jak dotąd. Zdarzenia usuniętych sprintów i projektów mogą zostać w tabeli; API ich nie udostępnia (404).

### 2.3. Estymacje: wartości historyczne

Raport używa estymacji z dziennika, nie bieżącej wartości zadania. Estymacja zadania w chwili *t* to wartość z jego ostatniego zdarzenia o `occurredAt ≤ t`. Zmiany po zamknięciu sprintu nie zmieniają jego raportu ani wykresów.

### 2.4. Brak historii

Sprint ma historię (`historyAvailable: true`), gdy dziennik zawiera zdarzenia `ADDED` z `occurredAt` równym `startDate`.

Dziennik zdarzeń sprintu (`SprintEvent`) rejestruje zdarzenia od momentu wdrożenia mechanizmu zapisu historii — sprinty utworzone, uruchomione lub zamknięte przed wdrożeniem nie mają pełnej historii w `sprint_event`, a historia zmian zakresu, estymacji oraz statusów nie jest odtwarzana wstecz z bieżącego stanu tabel `sprint` i `issue`. Sprint utworzony przed wdrożeniem, ale uruchomiony już po nim, będzie miał pełną historię (ponieważ zdarzenia początkowe powstają przy starcie sprintu). Sprinty już aktywne w chwili wdrożenia nie mają zakresu początkowego, a częściowy dziennik nie jest używany.

Nie zwracamy wymyślonych ani zgadywanych wartości — czego nie da się ustalić, ma wartość `null` (dla wykresów `burndown` i `burnup` zwracamy `historyAvailable: false` oraz `points: []`).

| Sprint bez historii | Zachowanie |
|---|---|
| `PLANNED` | Liczniki i sumy story points z bieżących zadań sprintu; `historyAvailable: false`, `initialIssueCount: null`. |
| `ACTIVE` | Jak wyżej. |
| `FINISHED` | Liczba ukończonych i velocity z zadań `DONE` nadal przypisanych do sprintu (bieżące estymacje); `initialIssueCount`, `incompleteIssueCount`, `incompletePoints` równe `null`. |
| Wykresy (każdy stan) | `historyAvailable: false`, `points: []`. |

### 2.5. Schemat bazy

Projekt nie używa Flyway ani Liquibase. Nową kolumnę `endDate` i tabelę zdarzeń tworzy Hibernate (`spring.jpa.hibernate.ddl-auto: update`) przy starcie aplikacji; ręczne kroki nie są potrzebne. Nowa kolumna dopuszcza `null`, więc istniejące dane pozostają poprawne.

## 3. Reguły obliczeń

### 3.1. Raport i velocity (WF-1, WF-2)

- **Zakres sprintu** = zadania dodane (`ADDED`) i nieusunięte (`REMOVED`) do `endDate`, a dla sprintu aktywnego do chwili obecnej.
- `initialIssueCount` = liczba zadań z zakresu początkowego.
- `completedIssueCount`, `velocity` = zadania z zakresu, które mają `COMPLETED`.
- `incompleteIssueCount`, `incompletePoints` = pozostałe zadania z zakresu.
- Przy zmianach zakresu w trakcie sprintu suma ukończonych i nieukończonych może różnić się od `initialIssueCount`.
- Sprint bez zadań: liczniki i sumy równe 0.

### 3.2. Burndown i burnup (WF-3, WF-4)

Dla chwili *t*:

```text
totalScope(t) = suma estymacji zadań w zakresie w chwili t
completed(t)  = suma estymacji zadań z zakresu ukończonych do chwili t
remaining(t)  = totalScope(t) - completed(t)
```

Bez zmian zakresu `remaining` to praca początkowa pomniejszona o ukończoną (reguła z WF-3). Dodanie zadania w trakcie sprintu podnosi `totalScope` i `remaining`; usunięcie je obniża, razem z `completed`, jeśli zadanie było ukończone. Wartości nigdy nie są ujemne.

Punkty (chronologicznie):

1. Stan początkowy, `timestamp = startDate`.
2. Stan na koniec każdej doby UTC przed dniem zakończenia, `timestamp = <data>T23:59:59Z` (obejmuje wszystkie zdarzenia z tej doby).
3. Stan końcowy: `timestamp = endDate`, a dla sprintu aktywnego — chwila obecna.

- Dzień bez zdarzeń powtarza poprzednią wartość.
- Nie zwracamy punktów z przyszłości ani linii idealnej, bo aplikacja nie przechowuje planowanej daty końca.
- Sprint `PLANNED` lub bez historii: HTTP 200, `historyAvailable: false`, `points: []`.
- Sprint bez estymowanych zadań: normalne punkty z wartościami 0.
- „Chwila obecna” pochodzi z wstrzykiwanego `java.time.Clock`, aby testy były deterministyczne.
- Zadania spoza sprintu (w tym zadania z innych sprintów lub bez przypisania do analizowanego sprintu) nie wpływają na `totalScope`, `completed` ani `remaining`.
- Brak estymacji (`null`) lub wartość ujemna traktowane są jako `0` story points; usunięcie zadania (`REMOVED`) usuwa je z bieżącego zakresu i z ukończonych w tym zakresie, a wartości `completed` oraz `remaining` są clamped do zakresu nieujemnego (z `completed <= totalScope`).
- Sprinty bez zdarzenia początkowego `ADDED` z `occurredAt` równym `startDate` (oraz sprinty `PLANNED`) nie odtwarzają historii wstecz — zwracają `historyAvailable: false` i `points: []`.
### 3.3. Porównanie sprintów (WF-5)

- Wszystkie sprinty wskazanego projektu (`PLANNED`, `ACTIVE`, `FINISHED`), także bez ukończonych zadań.
- Kolejność: `startDate` rosnąco, sprinty bez daty na końcu, przy remisie `id` rosnąco. Dla sprintu `PLANNED` `startDate` to data planowana.
- Liczby i velocity są takie same jak w raporcie pojedynczego sprintu.
- Projekt bez sprintów: HTTP 200 i pusta lista. Nieistniejący projekt: 404.

### 3.4. Filtr dat (WF-6)

- Parametry `from` i `to` w formacie `yyyy-MM-dd`, oba opcjonalne, granice włącznie, daty w UTC.
- Reguła **nakładania się**: sprint pasuje, gdy `data(startDate) ≤ to` i `data(końca) ≥ from`. Brak parametru oznacza brak ograniczenia z tej strony.
- Koniec sprintu `FINISHED` to `endDate`, a sprintu `ACTIVE` — dzisiejsza data.
- Gdy podano `from` lub `to`, sprinty `PLANNED` są pomijane (nie mają faktycznego okresu).
- `from > to` lub zły format: 400.

### 3.5. Wydajność (WNF-5)

Zdarzenia i zadania wszystkich sprintów zestawienia są pobierane zbiorczo (`sprintId IN (...)`), bez zapytania na każde zadanie lub sprint.

## 4. API

### 4.1. Endpointy

| Metoda i ścieżka | Odpowiedź | Wymaganie |
|---|---|---|
| `GET /api/sprint/{sprintId}/report` | `SprintReportDTO` | WF-1, WF-2 |
| `GET /api/sprint/{sprintId}/burndown` | `BurndownDTO` | WF-3 |
| `GET /api/sprint/{sprintId}/burnup` | `BurnupDTO` | WF-4 |
| `GET /api/scrum-project/{projectId}/sprint-comparison?from&to` | `SprintComparisonDTO` | WF-5, WF-6 |
| `GET /api/scrum-project/{projectId}/sprint-comparison/csv?from&to` | `text/csv` | WF-7 |

### 4.2. Konwencje

- Moduł w pakiecie `io.github.student.agile.analytics`, DTO w `analytics.dto`.
- Znaczniki czasu: ISO-8601 w UTC (`2026-03-02T09:00:00Z`). Daty w parametrach: `yyyy-MM-dd`.
- Pola bez wartości są obecne w JSON jako `null`. Listy nigdy nie są `null`.

### 4.3. Odpowiedzi

Wartości w przykładach są poglądowe. Opisują jeden sprint: na starcie trzy zadania (5, 3 i bez estymacji), 3 marca dodano zadanie za 2 pkt i ukończono zadanie za 5 pkt, 4 marca ukończono zadanie bez estymacji.

`SprintReportDTO`:

```json
{
  "sprintId": 12,
  "sprintName": "Sprint 4",
  "projectId": 3,
  "state": "FINISHED",
  "startDate": "2026-03-02T09:00:00Z",
  "endDate": "2026-03-05T15:00:00Z",
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "initialIssueCount": 3,
  "completedIssueCount": 2,
  "incompleteIssueCount": 2,
  "velocity": 5,
  "incompletePoints": 5
}
```

`BurndownDTO`:

```json
{
  "sprintId": 12,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "timestamp": "2026-03-02T09:00:00Z", "remaining": 8 },
    { "timestamp": "2026-03-02T23:59:59Z", "remaining": 8 },
    { "timestamp": "2026-03-03T23:59:59Z", "remaining": 5 },
    { "timestamp": "2026-03-04T23:59:59Z", "remaining": 5 },
    { "timestamp": "2026-03-05T15:00:00Z", "remaining": 5 }
  ]
}
```

`BurnupDTO`:

```json
{
  "sprintId": 12,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "timestamp": "2026-03-02T09:00:00Z", "completed": 0, "totalScope": 8 },
    { "timestamp": "2026-03-02T23:59:59Z", "completed": 0, "totalScope": 8 },
    { "timestamp": "2026-03-03T23:59:59Z", "completed": 5, "totalScope": 10 },
    { "timestamp": "2026-03-04T23:59:59Z", "completed": 5, "totalScope": 10 },
    { "timestamp": "2026-03-05T15:00:00Z", "completed": 5, "totalScope": 10 }
  ]
}
```

`SprintComparisonDTO`:

```json
{
  "projectId": 3,
  "unit": "STORY_POINTS",
  "from": "2026-03-01",
  "to": "2026-03-31",
  "sprints": [
    {
      "sprintId": 12,
      "sprintName": "Sprint 4",
      "state": "FINISHED",
      "startDate": "2026-03-02T09:00:00Z",
      "endDate": "2026-03-05T15:00:00Z",
      "historyAvailable": true,
      "completedIssueCount": 2,
      "incompleteIssueCount": 2,
      "velocity": 5
    }
  ]
}
```

### 4.4. CSV (WF-7)

- Te same dane, filtry i kolejność co w `sprint-comparison`.
- `Content-Type: text/csv; charset=UTF-8`, `Content-Disposition: attachment; filename="sprint-comparison-project-{projectId}.csv"`.
- Separator: przecinek; koniec wiersza: CRLF. Pola zawierające przecinek, cudzysłów, CR lub LF są ujęte w cudzysłowy, a cudzysłowy w środku podwojone (RFC 4180).
- Wartość `null` to puste pole. Pusty wynik to sam nagłówek.

```text
projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,incompleteIssueCount,velocity
3,12,Sprint 4,2026-03-02T09:00:00Z,2026-03-05T15:00:00Z,2,2,5
```

### 4.5. Dostęp i błędy (WNF-6, #138)

Endpointy analityki wymagają tokenu JWT, a użytkownik (`preferred_username`) musi być właścicielem projektu (`Project.projectOwner`) lub jego członkiem (`Project.userIDs`). Dla sprintu liczy się projekt, do którego należy. Istniejące endpointy `/api/sprint` nie sprawdzają członkostwa i nie są w tym zakresie zmieniane.

| Status | `code` | Kiedy |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Zły typ lub format parametru, `from > to`. |
| 401 | — | Brak lub błędny token. Odpowiedź generuje Spring Security, bez treści `ApiErrorDTO`. |
| 403 | `ACCESS_DENIED` | Użytkownik nie należy do projektu. |
| 404 | `SPRINT_NOT_FOUND`, `PROJECT_NOT_FOUND` | Zasób nie istnieje (sprawdzane przed dostępem). |
| 409 | `CONFLICT` | Operacja niedozwolona w danym stanie sprintu, np. edycja zamkniętego. Zwracają ją endpointy `/api/sprint` w formacie `ApiError` ([error-handling.md](error-handling.md)). |

Endpointy analityki nie używają kodu 422. `ApiErrorDTO` nie zawiera stack trace ani szczegółów wewnętrznych:

```json
{
  "timestamp": "2026-03-05T15:00:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Parameter 'from' must not be after 'to'",
  "path": "/api/scrum-project/3/sprint-comparison"
}
```
