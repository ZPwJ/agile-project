# Zmiany schematu bazy danych

Projekt aktualizuje schemat mechanizmem Hibernate (`spring.jpa.hibernate.ddl-auto: update`). Nie ma osobnych skryptów migracji: wystarczy uruchomić nową wersję aplikacji na istniejącej bazie.

## Rzeczywiste daty sprintu (tabela `sprint`)

| Kolumna | Typ w PostgreSQL | `null` | Znaczenie |
|---|---|---|---|
| `started_at` | `timestamp(6) with time zone` | dozwolony | chwila uruchomienia sprintu |
| `ended_at` | `timestamp(6) with time zone` | dozwolony | chwila zakończenia sprintu |

Kolumny są niezależne od `start_date`, która może być datą planowaną.

### Powód

Zakończenie sprintu usuwało go z bazy, więc nie dało się przygotować raportów dla zakończonych sprintów. Teraz sprint zostaje w bazie z `is_done = true`, `active = false` i ustawionym `ended_at`. Zadania są od niego odpinane jak wcześniej.

### Istniejące dane

- Istniejące sprinty mają po aktualizacji `started_at` i `ended_at` równe `null`. Wartości nie są uzupełniane z `start_date`, bo nie wiadomo, czy to rzeczywista data rozpoczęcia.
- Sprint aktywny w chwili aktualizacji po zakończeniu ma `ended_at`, a `started_at` pozostaje `null`.
- Sprintów zakończonych przed aktualizacją nie da się odtworzyć, bo zostały usunięte.

### Sprawdzenie

Po uruchomieniu aplikacji:

```sql
select column_name, data_type, is_nullable, datetime_precision
from information_schema.columns
where table_name = 'sprint' and column_name in ('started_at', 'ended_at');
```

Oczekiwany wynik: dwa wiersze, typ `timestamp with time zone`, `is_nullable = YES`, precyzja 6.

### Wycofanie

Starsza wersja aplikacji ignoruje dodatkowe kolumny, więc nie trzeba ich usuwać. Zakończone sprinty zostaną w bazie i nie pojawią się na liście sprintów nieaktywowanych. Starsza wersja nie blokuje jednak dodawania zadań do zakończonego sprintu ani jego ponownego uruchomienia.

## Dziennik zdarzeń sprintu (tabela `sprint_issue_event`)

Nowa tabela. Istniejące tabele się nie zmieniają.

| Kolumna | Typ w PostgreSQL | `null` | Znaczenie |
|---|---|---|---|
| `sprint_issue_eventid` | `integer`, klucz główny | nie | identyfikator zdarzenia |
| `sprintid` | `integer` | nie | sprint |
| `issueid` | `integer` | nie | zadanie |
| `type` | `varchar` | nie | `COMMITTED`, `ADDED`, `REMOVED`, `COMPLETED` |
| `estimation` | `integer` | dozwolony | estymacja w story points |
| `occurred_at` | `timestamp(6) with time zone` | nie | chwila zdarzenia |

Dodatkowo powstają:

- sekwencja `sprint_issue_event_seq` (krok 50),
- indeks `sprint_issue_event_sprint_issue_idx` na `(sprintid, issueid)`, używany do szukania ostatniego wejścia zadania do zakresu i, przez pierwszą kolumnę, do odczytu historii sprintów,
- ograniczenie `sprint_issue_event_type_check` na wartości `type`. `ddl-auto: update` go nie zmienia, więc dodanie nowego typu wymaga ręcznej zmiany ograniczenia.

`sprintid` i `issueid` nie mają kluczy obcych, aby historia nie blokowała usuwania zadań, sprintów i projektów.

### Kiedy powstają zdarzenia

| Operacja | Zdarzenie |
|---|---|
| uruchomienie sprintu | `COMMITTED` dla każdego zadania, z czasem równym `started_at` |
| dodanie zadania do aktywnego sprintu | `ADDED` |
| usunięcie zadania z aktywnego sprintu | `REMOVED`; żądanie dla sprintu, do którego zadanie nie należy, jest odrzucane |
| usunięcie zadania z systemu, gdy jest w aktywnym sprincie | `REMOVED` |
| przejście zadania do `DONE` | `COMPLETED` |
| zakończenie sprintu | brak zdarzeń |

Zakończenie sprintu nie zapisuje zdarzeń, choć Issue #102 wymienia `stopSprint` wśród miejsc zapisu. Koniec historii wyznacza `sprint.ended_at`, a skład sprintu na koniec wynika ze zdarzeń. Zdarzenia `REMOVED` dla zadań nieukończonych zaniżyłyby zakres i wyzerowały ich liczbę.

### Jak czytać zdarzenia

- Zakres: suma `COMMITTED` i `ADDED` minus suma `REMOVED`.
- Praca ukończona: suma `COMPLETED`. Usunięcie ukończonego zadania odejmuje je także od pracy ukończonej.
- `REMOVED` i `COMPLETED` mają estymację z ostatniego `COMMITTED` lub `ADDED` tego zadania w tym sprincie, nie bieżącą. Dzięki temu praca ukończona nie przekracza zakresu.
- Historię sprintu uznajemy za dostępną, gdy ma co najmniej jedno zdarzenie `COMMITTED`.
- Dla zakończonego sprintu pomijamy zdarzenia z `occurred_at` późniejszym niż `sprint.ended_at`. `SprintEventReader` zwraca wszystkie zdarzenia, więc ten filtr należy do czytającego. Dzięki blokadzie sprintu (niżej) takie zdarzenia nie powinny już powstawać; filtr zostaje jako zabezpieczenie dla danych zapisanych przed jej wprowadzeniem i dla operacji bez blokady.
- Odczyt: `SprintEventReader.findBySprintIDs`, jednym zapytaniem, rosnąco po czasie i identyfikatorze.

### Równoległe zmiany sprintu

Poniższe operacje najpierw blokują wiersz sprintu (blokada pesymistyczna, w PostgreSQL `SELECT ... FOR NO KEY UPDATE`), a dopiero potem czytają jego zadania:

- uruchomienie sprintu,
- zakończenie sprintu,
- każda zmiana statusu zadania,
- dodanie zadania do sprintu i usunięcie go ze sprintu,
- usunięcie zadania z systemu,
- usunięcie sprintu.

Druga operacja na tym samym sprincie czeka na zakończenie pierwszej i widzi jej wynik. Przejście do `DONE` równoległe z zakończeniem sprintu albo zdąży przed nim i liczy się jako ukończone, albo zostaje odrzucone. `ended_at` jest pobierane po założeniu blokady, więc zdarzenia wcześniejszych operacji nie są od niego późniejsze. Operacje z listy zakładają blokadę sprintu przed zmianą zadań, w tej samej kolejności, dzięki czemu nie zakleszczają się z zakończeniem.

Dodanie zadania do sprintu i usunięcie zadania z systemu po blokadzie sprintu blokują także wiersz zadania. Dzięki temu równoległe operacje na tym samym zadaniu, np. dodanie go do dwóch różnych sprintów, wykonują się po kolei, a druga widzi przypisanie z pierwszej. Kolejność blokad jest zawsze ta sama: najpierw sprint, potem zadanie.

Skutki:

- zmiany w obrębie jednego sprintu wykonują się po kolei,
- PostgreSQL domyślnie czeka na blokadę bez limitu czasu (transakcje są krótkie),
- gdy zadanie zostanie w tym czasie przeniesione do innego sprintu, zmiana statusu i usunięcie zadania są odrzucane i trzeba je powtórzyć.

Poza blokadą pozostają (wnioski z analizy kodu, nie odtworzone testem):

- dwa jednoczesne uruchomienia różnych sprintów w jednym projekcie mogą oba się udać, bo każde blokuje inny wiersz,
- edycja zadania (`updateIssue`) i przypisywanie osoby: grozi im utracona aktualizacja, opisana w ograniczeniach.

### Ograniczenia

- Brak historii sprzed wdrożenia. Sprint aktywny w chwili aktualizacji nie ma `COMMITTED`, a jego późniejsze zdarzenia nie wystarczają do odtworzenia przebiegu.
- Zmiana estymacji po wejściu zadania do zakresu nie jest zapisywana i nie wpływa na raport tego sprintu.
- Zdarzenia zostają po usunięciu zadania, sprintu lub projektu.
- Samo `COMMITTED` nie dowodzi, że historia jest pełna: po okresie działania starszej wersji może w niej być luka, a aplikacja jej nie oznacza.
- Od #99 aplikacja odrzuca ujemną estymację przy zapisie zadania (400), ale wartości zapisane wcześniej nie są poprawiane. Przy obliczeniach ujemna estymacja jest traktowana jak 0, także wartość już zapisana w zdarzeniach (uzgodnione w #172). `SprintEventReader` zwraca wartości zapisane, więc regułę stosuje czytający.
- Utracona aktualizacja (lost update) w `updateIssue` oraz przy przypisywaniu osoby (`assignCurrentUserToIssue`, `deleteUserToIssueAssignment`): operacje te zapisują cały wiersz zadania i nie blokują ani sprintu, ani zadania przed odczytem, więc wykonane równocześnie z zakończeniem sprintu, dodaniem zadania do sprintu lub usunięciem go ze sprintu mogą przywrócić zadaniu poprzedni sprint i status. Dziennik przestaje wtedy odpowiadać przypisaniu, np. zostaje `ADDED` bez `REMOVED`, choć zadania nie ma w sprincie. Wniosek z analizy kodu, nie odtworzony testem.
- Sprinty mogą zawierać zadania z innego projektu lub zadania `DONE` dodane przed tą zmianą. Takie dodania są teraz odrzucane, a sprintu z takim zadaniem nie da się uruchomić: trzeba je najpierw usunąć ze sprintu. Istniejące dane nie są poprawiane, więc sprint aktywny w chwili wdrożenia może je nadal zawierać.

### Sprawdzenie

```sql
select indexname from pg_indexes where tablename = 'sprint_issue_event';
```

Oczekiwane: klucz główny i `sprint_issue_event_sprint_issue_idx`.

### Wycofanie

Starsza wersja aplikacji ignoruje nową tabelę. Nie zapisuje zdarzeń, więc historia sprintów trwających po wycofaniu będzie niepełna.
