# dokumentacja zmian do Pull Requesta

## Zmiany w istniejących funkcjonalnościach
- Do encji sprintu dodane nowe pole z datą zakończenia. Można je edytować tymi samymi endpointami, co datę rozpoczęcia oraz jest automatycznie ustawiane przy kończeniu sprintu, jeśli było puste. Nie może być większa od daty rozpoczęcia.
- Endpointy GET w sprint-rest-controller zwracają datę zakończenia sprintu.
- PATCH /api/sprint/project/{id}/stop nie usuwa sprintu, tylko ustawia go jako zakończony. Jednoczeńsie usuwa z niego nieukończone zadania (dowolny status oprócz DONE), ukończone zadania pozostają w sprincie.
- Nie można rozpocząć ukończonego sprintu ani sprintu z datą zakończenia w przeszłości.
- Do encji zadania dodano datę ukończenia, nie można edytować jej ręcznie, jest ustawiana przy zmianie statusu na DONE.
- Dodana nowa encja SprintBacklogHistory przechowująca historię przyporządkowania zadań do sprintów.
- Dodany pomocnik SprintHistoryService dodający/usuwający zadania do sprintów z zapisem historii.
- Usunięcie zadania ze sprintu pozostawia ślad w historii, całkowite usunięcie zadania lub sprintu usuwa jego historię.
- Naprawiono błąd, w wyniku którego skrypt SQL wypełniający tabele słownikowe nie uruchamiał się.
- Zablokowano możliwość edycji ukończonych sprintów, aby użytkownicy nie zaburzali statystyk przez zmianę dat rozpoczęcia i zakończenia.

## Nowe funkcjonalności

### WF-1. Raport podsumowujący sprint
GET /api/report/{sprintID}
- Działa dla sprintów aktywnych lub ukończonych, dla nierozpoczętych zwraca błąd 400.
- Dla nieistniejącego sprintu zwraca błąd 404.
- Oprócz pól wymaganych w projekcie raport zawiera też: 
  - sprintStatusDesc: string, "DONE" lub "ACTIVE"
  - currentIssues - liczba zadań w sprincie w momencie liczenia raportu, na wypadek, gdyby nie była równa licznie zadań na początku
- Za ukończone uznawane są zadania o statusie `DONE`.
- Zadania bez estymacji są traktowane, jakby miały estymację 0, zwiększają liczbę zadań o 1.
- Lista zadań należących do sprintu i stan ich ukończenia jest pobierana dla momentu zakończenia sprintu (jeśli jej nie ma, to dla obecnej chwili). Wartości estymacji są aktualne, ponieważ historia zmian estymacji nie jest przechowywana.

### WF-2. Obliczanie velocity (issue #124)
- Dodany serwis `VelocityService` z metodą `calculateVelocity(Integer sprintId)`, obliczającą sumę estymacji ukończonych zadań w danym sprincie.
- Za ukończone uznawane są zadania o statusie `DONE`.
- Zadania nieukończone oraz zadania bez estymacji nie są uwzględniane w obliczeniach.
- Dla pustego sprintu zwracana jest wartość 0.
- W przypadku nieistniejącego sprintu zgłaszany jest wyjątek.
- Obliczenia wykorzystują aktualne wartości estymacji, ponieważ historia zmian estymacji nie jest przechowywana.
- Obliczanie velocity działa zarówno dla aktywnych, jak i zakończonych sprintów.

#### Testy
- Dodano 7 testów jednostkowych oraz 1 test integracyjny.
- Test integracyjny sprawdza poprawność obliczania velocity przed zakończeniem sprintu i po jego zakończeniu.
- Wszystkie testy zakończyły się poprawnie.
- Pokrycie instrukcji i gałęzi klasy `VelocityService` według JaCoCo wyniosło 100%.

Uruchomienie testów jednostkowych: `mvn -Dtest=VelocityServiceTest test`
Uruchomienie testu integracyjnego: `mvn -Dtest=VelocityIntegrationTest test`
Generowanie raportu pokrycia: `mvn clean test jacoco:report`

### WF-3. Wykres Burndown
`GET /api/analytics/sprints/{sprintId}/burndown`
- Zwraca dane wykresu Burndown (`BurndownChartDTO`): identyfikator i nazwę sprintu, jednostkę (`STORY_POINTS`), początkowy zakres (`initialScope`) oraz listę punktów dziennych (`date`, `remainingWork`).
- Dla nieistniejącego sprintu zwraca błąd `404`.
- Dla sprintu bez daty rozpoczęcia (`startDate`) zwraca pustą listę punktów.
- Wykres generowany jest od `startDate` do `endDate` (lub do bieżącej daty, jeśli sprint nie ma ustawionej daty zakończenia).
- Dzienny zakres zadań w sprincie pobierany jest z `SprintHistoryService`, a ukończenie zadań określane na podstawie statusu `DONE` oraz pola `doneDate` (z fallbackiem na `lastModifiedDate`).
- Zadania bez estymacji lub z wartością ujemną traktowane są jak estymacja `0`.

### WF-4. Wykres Burnup
`GET /api/analytics/sprints/{sprintId}/burnup`
- Zwraca dane wykresu Burnup (`BurnupChartDTO`): identyfikator i nazwę sprintu, jednostkę (`STORY_POINTS`) oraz listę punktów dziennych (`date`, `completed`, `totalScope`).
- Dla nieistniejącego sprintu zwraca błąd `404`.
- Dla sprintu bez daty rozpoczęcia (`startDate`) zwraca pustą listę punktów.
- Uwzględnia dynamiczne zmiany zakresu sprintu (`totalScope`) w poszczególnych dniach na podstawie `SprintHistoryService` oraz narastającą sumę ukończonych punktów (`completed`).
- Zakres czasowy liczony od `startDate` do `endDate` (lub do bieżącej daty dla aktywnego sprintu).

### Testy (WF-3 i WF-4)
- Dodano 7 testów jednostkowych serwisu (`SprintAnalyticsServiceImplTest`) oraz 4 testy warstwy kontrolera (`SprintAnalyticsRestControllerTest`), pokrywających m.in. brak sprintu (`404`), brak `startDate`, pusty sprint, respektowanie `endDate` oraz dynamiczne zmiany zakresu.
- Wszystkie testy zakończyły się poprawnie.
- Uruchomienie testów: `mvn -Dtest=SprintAnalyticsServiceImplTest,SprintAnalyticsRestControllerTest test`

## Migracja bazy danych do nowej wersji
Po uruchomieniu nowej wersi aplikacja spróbuje uzupełnić brakujące dane historyczne:
- Dla każdego zadania z przypisanym sprintem powstanie wiersz w tabeli Sprint_History_Service z datą rozpoczęcia równą LAST_MODIFIED_DATE zadania.
- Dla każdego ukończonego zadania data ukończenia zostanie uzupełniona LAST_MODIFIED_DATE zadania.
Statystyki będą generowane poprawnie od momentu przejścia na nową wersję.

# uwagi do grupy
- Zaleca się dodawanie/usuwanie zadań ze sprintów za pomocą SprintHistoryService, a nie bezpośrednio przez repozytorium, żeby nie zapomnieć o zapisie do historii.
- PostgreSql przechowuje czas z mniejszą dokładnościa, niż Java. W związku z tym wyszukiwanie w bazie danych dat z jakiegoś przedziału może nie zwrócić wiersza z datą równą końcowi przedziału. Z tego powodu przy pobieraniu historii z SprintHistoryRepository zaleca się zaokrąglanie dat do mikrosekund lub pobieranie z SprintHistoryService.

