---
sessionId: session-261126-182152-1m6z
---

# Wymagania

### Cel
Udostępnić dane do wykresu burndown dla wskazanego sprintu, bez tworzenia interfejsu graficznego.

### Zasady
- Zakres to zadania przypisane w chwili faktycznego uruchomienia sprintu; późniejsze dodanie nie wpływa na wykres, a usunięcie z zakresu nie zmienia zapisanej wartości. Estymacje są zamrażane przy starcie.
- Pierwszy punkt to suma estymacji początkowego zakresu; zadania już ukończone przy starcie zostają odjęte w dodatkowym punkcie z tym samym czasem. Brak estymacji oznacza 0.
- Kolejny punkt powstaje przy ukończeniu zadania należącego do początkowego zakresu. Aktualny kod nie pozwala ponownie otworzyć zadania `DONE`; gdyby to się zmieniło, wykres musi przywracać jego estymację.
- Usunięcie zadania ze sprintu nie oznacza ukończenia; po odłączeniu nie można zmienić jego statusu w tym sprincie. Usunięcia samego zadania z początkowego zakresu podczas aktywnego sprintu należy odmówić, aby nie utracić powiązania.
- Brak historii dla istniejących sprintów oznacza pustą listę i `historyAvailable: false`, a nie wartość zero. Wykres nie będzie dostępny po zakończeniu sprintu, który obecnie jest usuwany.

# Projekt techniczny

### Istniejący kod
`SprintServiceImpl.startSprint()` zapisuje tylko `initialIssueCount`; `IssueServiceImpl.changeIssueStatus()` zmienia status, a `stopSprint()` odpina zadania i usuwa sprint. `RaportSprintController` i `RaportSprintService` pokazują obecny wzorzec endpointu analitycznego. `ChartController` ma szkielet endpointu burndown, który obecnie zwraca `void`.

### Rozwiązanie
W jednej transakcji przy faktycznym starcie zapisać osobny znacznik czasu oraz początkowe zadania, ich estymacje i stan ukończenia, a także pierwszy punkt. Nie używać planowanego `startDate` jako czasu wykonania operacji. Przy zmianie statusu w tej samej transakcji zapisać punkt tylko dla rzeczywistego przejścia do `DONE` zadania z zapisanego zakresu; zachować kolejność również przy identycznych znacznikach czasu dzięki identyfikatorowi punktu. Zablokować współbieżne modyfikacje punktów dla tego samego sprintu, by nie gubić odjęć. Nie dopuszczać ujemnych estymacji przy zapisie zakresu; nie obcinać błędnych wyników po cichu.

### Pliki
- `resource/domain/`: nowe encje zapisanego zakresu i punktu burndown; powiązanie ze sprintem i usuwanie danych wraz z nim.
- `resource/repository/`: repozytoria nowych encji, pobieranie punktów według czasu i identyfikatora oraz blokada sprintu.
- `resource/service/SprintServiceImpl.java`, `IssueServiceImpl.java`: zapis danych przy starcie i ukończeniu oraz ochrona usuwania zadania.
- `resource/service/`, `resource/controller/`, `resource/dto/`: serwis odczytu, endpoint analityczny i DTO odpowiedzi, wzorowane na raporcie sprintu.
- `README.md`: zasady, ograniczenia i przykład odpowiedzi; testy w `src/test/java/io/github/student/agile/`.

### Kontrakt
`GET /api/analytics/burndown/sprint/{sprintId}` zwraca `sprintId`, `unit: "estimationPoints"`, `historyAvailable` i `points` zawierające `timestamp` oraz `remaining`. Nieistniejący sprint zwraca HTTP 404. Sprint z zapisanym zakresem bez estymacji zwraca punkt początkowy 0. Dane dla przyszłych chwil nie są generowane. Schemat nowych tabel należy przygotować dla PostgreSQL zgodnie z konfiguracją projektu; istniejących danych historycznych nie uzupełniać fikcyjnie.

```mermaid
graph LR
StartSprint --> Zakres
StartSprint --> Punkty
ZmianaStatusu --> Zakres
ZmianaStatusu --> Punkty
API --> Serwis
Serwis --> Punkty
```

# Testowanie

### Scenariusze
Testy repozytorium i serwisów na wzór `SprintServiceTest` i `RaportSprintServiceTest`, a także test odpowiedzi HTTP: kolejność i wartości punktów, zadania już ukończone przy starcie, brak estymacji, brak historii, brak sprintu, zmiana estymacji oraz dodanie i odłączenie zadania. Sprawdzić zapobieganie podwójnemu odjęciu, ochronę przed usunięciem zadania, transakcyjność, równoczesne ukończenia i usunięcie danych po zakończeniu sprintu. Uruchomić `mvn test`.

# Delivery Steps

### ✓ Step 1: Zapisz zakres i punkt początkowy
Uruchomienie sprintu zapisuje wiarygodną podstawę wykresu.
- Dodaj encje i repozytoria początkowego zakresu oraz punktów wraz ze schematem bazy.
- W `SprintServiceImpl.startSprint()` zapisz faktyczny czas, zamrożone estymacje i stany zadań oraz punkty początkowe w jednej transakcji.
- Dodaj testy startu, brakujących i niepoprawnych estymacji oraz zadań już ukończonych.

### ✓ Step 2: Zapisuj zmiany pozostałej pracy
Ukończenie zadania początkowego zakresu dodaje poprawny punkt burndown.
- W `IssueServiceImpl.changeIssueStatus()` odnotuj przejście do `DONE` z użyciem zamrożonej estymacji i blokady sprintu.
- Zabezpiecz usuwanie zadań z początkowego zakresu i utrzymaj ustalone zasady zmian zakresu.
- Przetestuj kolejność, wielokrotne operacje, zmianę zakresu i współbieżność.

### ✓ Step 3: Udostępnij i opisz dane wykresu
Klient może pobrać uporządkowane punkty przez API.
- Dodaj DTO i serwis, a istniejący `ChartController` podłącz do serwisu; zwracaj 404 oraz oznaczenie braku historii. Osobny mapper jest opcjonalny.
- Opisz kontrakt i ograniczenia w `README.md`.
- Dodaj testy endpointu i usuwania danych przy zakończeniu sprintu; uruchom `mvn test`.