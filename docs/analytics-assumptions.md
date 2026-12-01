# Moduł analityczny sprintów: założenia i kontrakt

## 1. Status

Koncepcja z Issue #100 została omówiona i uzgodniona na spotkaniu zespołu.

Kontrakt DTO, sygnatury serwisów, adresy endpointów i ustalenia pomocnicze powstały jako **propozycje, do potwierdzenia**. Oznaczenia przy poszczególnych ustaleniach zostawiamy, żeby było widać, skąd pochodzi każda reguła.

### Stan implementacji

Wszystkie zadania 01–16 (#97–#112) są zamknięte, a ich zmiany są w gałęzi `feature/i1s-7_7-g3`. Opisane tu reguły odpowiadają kodowi w tej gałęzi.

| Obszar | Issue | PR |
|---|---|---|
| Założenia i kontrakt | #100 | #172 |
| Rzeczywiste daty sprintu, zachowanie zakończonego sprintu | #101 | #173 |
| Dziennik zdarzeń sprintu | #102 | #174 |
| Wspólny serwis metryk, velocity | #104 | #177 |
| Raport sprintu | #103 | #178 |
| Burndown | #105 | #179 |
| Burnup | #106 | #180 |
| Porównanie sprintów, filtr dat, CSV | #107, #108, #109 | #181, #182, #183 |
| Dane demonstracyjne, Swagger | #110 | #186 |
| Testy integracyjne | #111 | #185 |
| Uruchomienie lokalne, obsługa błędów, JaCoCo | #98, #99, #112 | #188, #189, #187 |

Kwestie, które pozostają otwarte po zakończeniu modułu (sekcja 9):

- D5: edycja i usuwanie zakończonego sprintu nie są blokowane.
- D17: członek projektu dodany po adresie e-mail nie jest rozpoznawany przy kontroli dostępu do raportów, bo liczy się login.
- D18: kontrola członkostwa w endpointach spoza modułu analitycznego i usuwanie projektu, którego sprint ma zadania.

Oznaczenia:

| Oznaczenie | Znaczenie |
|---|---|
| **[WYMAGANIE]** | wynika z wymagań projektu (`WF-x`, `WNF-x`) |
| **[UZGODNIONE]** | koncepcja z Issue #100 |
| **[PROPOZYCJA]** | propozycja, do potwierdzenia |
| **[DO USTALENIA]** | kwestia otwarta, opisana jako `D1`…`D21` w sekcji 9 |
| *przyjęte w implementacji* | rozwiązanie wdrożone we wskazanym PR, do potwierdzenia przez zespół |

## 2. Pojęcia

- **[PROPOZYCJA]** Status końcowy: wyłącznie `DONE`. Zadanie w każdym innym statusie jest nieukończone. Zdarzenie ukończenia powstaje tylko przy przejściu do `DONE` — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół.
- **[PROPOZYCJA]** Jednostka estymacji: story points.
- **[PROPOZYCJA]** Zadanie bez estymacji (`null`) wlicza się do liczby zadań, a do sumy punktów dodaje 0.
- **[UZGODNIONE]** Daty i czas: UTC, format ISO-8601. „Dzień” wykresu to data kalendarzowa UTC.
- **[UZGODNIONE]** `startedAt` i `endedAt` są rzeczywiste i odrębne od planowanej `startDate`.

## 3. Historia sprintu i zakończenie sprintu

- **[UZGODNIONE]** Historia dla burndown i burnup: dziennik zdarzeń. Tabela zdarzeń sprintu (`COMMITTED`, `ADDED`, `REMOVED`, `COMPLETED`) z estymacją i czasem zdarzenia.
- **[UZGODNIONE]** Wykresy są liczone z dziennika, a nie ze stanu bieżącego.
- **[UZGODNIONE]** Sprinty bez historii (sprzed wdrożenia): `historyAvailable=false`, tylko punkty wiarygodne (szczegóły: D11).
- **[UZGODNIONE]** Zakończony sprint pozostaje w bazie. `stopSprint` ustawia `isDone=true`, `active=false` i `endedAt`.
- **[UZGODNIONE]** Zadania nieukończone wracają do backlogu produktu (`TO_DO`), a skład sprintu jest odtwarzany z dziennika zdarzeń.

### Kiedy powstają zdarzenia

Zasady z tej części są przyjęte w implementacji (PR #174), do potwierdzenia przez zespół.

| Operacja | Zdarzenie |
|---|---|
| uruchomienie sprintu | `COMMITTED` dla każdego zadania, z czasem równym `startedAt` |
| dodanie zadania do aktywnego sprintu | `ADDED` |
| usunięcie zadania z aktywnego sprintu | `REMOVED`; żądanie przez sprint, do którego zadanie nie należy, jest odrzucane |
| usunięcie zadania z systemu, gdy jest w aktywnym sprincie | `REMOVED` (D4) |
| przejście zadania do `DONE` | `COMPLETED` |
| zakończenie sprintu (`stopSprint`) | brak zdarzeń |

- Dla sprintu nieaktywnego zdarzenia nie powstają (D6).
- `stopSprint` nie zapisuje zdarzeń, inaczej niż w opisie Issue #102. Koniec historii wyznacza `endedAt`, a skład sprintu na koniec wynika ze zdarzeń.
- Co najmniej jedno zdarzenie `COMMITTED` jest podstawą do ustawienia `historyAvailable` w raporcie #103. Burndown i burnup dodatkowo sprawdzają, czy można odtworzyć całą serię (D11).
- Usunięcie zadania przez sprint, do którego nie należy (także gdy zadanie nie ma sprintu), jest odrzucane i niczego nie zmienia (D3) — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół.
- Reguła dla czytających (zadania 08–11): zdarzenia z `occurredAt` późniejszym niż `endedAt` zakończonego sprintu pomijać. Operacje zmieniające sprint i jego zadania blokują wiersz sprintu, więc takie zdarzenia nie powinny powstawać; reguła zostaje jako zabezpieczenie dla starszych danych i operacji bez blokady (`docs/schema-changes.md`). `SprintEventReader` jej nie egzekwuje i zwraca wszystkie zdarzenia — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół.

### Model danych

Zmiany modelu danych realizują zadania 05 (#101: pola `startedAt`, `endedAt`) i 06 (#102: dziennik zdarzeń). Schemat aktualizuje się mechanizmem używanym w projekcie (`ddl-auto: update`); nowe kolumny dopuszczają `null` (WNF-4). Szczegóły: `docs/schema-changes.md`, dodawany w PR #173 i #174.

## 4. Reguły obliczeń

### 4.1. Raport sprintu (WF-1)

- **[WYMAGANIE]** Raport dotyczy wyłącznie wskazanego sprintu i zawiera: identyfikator i nazwę sprintu, identyfikator projektu, daty rozpoczęcia i zakończenia, początkową liczbę zadań, liczbę ukończonych i nieukończonych, velocity oraz sumę estymacji zadań nieukończonych.
- **[WYMAGANIE]** Brak estymacji nie powoduje awarii. Nieistniejący sprint daje odpowiedź błędu (404).
- **[PROPOZYCJA]** Raport sprintu, który się jeszcze nie rozpoczął: 409 z komunikatem.
- **[DO USTALENIA]** Sposób liczenia zadań przy zmianach zakresu: D9.

### 4.2. Velocity (WF-2)

- **[WYMAGANIE]** Velocity to suma estymacji zadań ukończonych w danym sprincie. Zadania nieukończone jej nie zwiększają, a brak estymacji nie powoduje błędu.
- **[WYMAGANIE]** Testy obejmują: sprint bez zadań, sprint z zadaniami nieukończonymi i zadania bez estymacji.
- Velocity liczy się z dziennika zdarzeń, bo po zakończeniu sprintu zadania są od niego odpięte (D1, D8) — przyjęte w implementacji (PR #173 i #174), do potwierdzenia przez zespół. Samo obliczanie należy do zadania 08.
- `COMMITTED` i `ADDED` zapisują estymację z chwili zdarzenia. `REMOVED` i `COMPLETED` kopiują estymację z ostatniego `COMMITTED` lub `ADDED` tego zadania w tym sprincie, więc velocity liczy się z wartości, z którą zadanie weszło do zakresu (D2) — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół.

#### Obliczanie metryk w zadaniu #104

- Serwis odtwarza zakres jednego sprintu w kolejności `occurredAt`, a przy tym samym czasie według identyfikatora zdarzenia. Dla zakończonego sprintu stan końcowy obejmuje zdarzenia do `endedAt` włącznie. Dla aktywnego sprintu wynika z historii dostępnej przy odczycie.
- Początkowy licznik obejmuje zadania z migawki `COMMITTED`. `COMMITTED` i `ADDED` wprowadzają zadanie z zapisaną estymacją, a `COMPLETED` oznacza je jako ukończone. `REMOVED` usuwa zadanie z zakresu i z pracy ukończonej. Ponowne `ADDED` rozpoczyna nowe przypisanie z nową estymacją. Velocity obejmuje ukończone zadania pozostałe w zakresie. Brakujące i ujemne estymacje dają 0 punktów (D3, D9, D20).
- Brak `COMMITTED` daje nieznane metryki. Wykrywalna niespójność późniejszych zmian, np. ukończenie zadania spoza zakresu, daje `null` dla metryk końcowych. Znany początkowy licznik można nadal podać (D11). Dziennik może nie ujawnić luki, jeżeli brakujące zdarzenie nie pozostawiło wykrywalnej niespójności.
- Raport może odczytać historię pojedynczego sprintu przez wspólny serwis. Zestawienie pobiera historię zbiorczo i może przekazać zdarzenia do tej samej kalkulacji bez kolejnego zapytania. Eksport korzysta z wyniku zestawienia.

### 4.3. Burndown (WF-3)

- **[WYMAGANIE]** Każdy punkt ma znacznik czasu i pozostałą pracę, a jednostka jest jednoznaczna. Punkty są chronologiczne, wartości nieujemne. Nie wolno przedstawiać wymyślonych danych jako rzeczywistych.
- **[UZGODNIONE]** Pozostała praca = zakres w chwili t minus praca ukończona do chwili t. Dodanie zadania podnosi linię, usunięcie ją obniża. Wartości są nieujemne.
- Zakres to suma `COMMITTED` i `ADDED` minus suma `REMOVED`, a praca ukończona to suma `COMPLETED`. Usunięcie ukończonego zadania odejmuje je także od pracy ukończonej (D2, D3) — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. Przy nieujemnych estymacjach praca ukończona nie przekracza zakresu. Obliczenia należą do zadań 08–10. Pomijanie zdarzeń po `endedAt` zakończonego sprintu: reguła dla czytających w sekcji 3.
- **[UZGODNIONE]** Krok burndown: punkt początkowy plus jeden punkt na każdy dzień (stan na koniec dnia) od `startedAt` do `endedAt` (dla sprintu aktywnego do chwili bieżącej).

#### Obliczanie burndown w zadaniu #105

Poniższe reguły, w tym D10, D11, D12 i D14 w zakresie burndown, są przyjęte w implementacji (PR #179), do potwierdzenia przez zespół.

- `GET /api/report/sprint/{sprintID}/burndown` zwraca `sprintID`, jednostkę `STORY_POINTS`, `historyAvailable` i listę `points`. Punkt zawiera `timestamp` (ISO-8601, UTC) i `remainingPoints` (Long).
- Punkt startowy to suma estymacji z migawki `COMMITTED` zapisanej w `startedAt`. Następne punkty pokazują stan na koniec każdej daty UTC (ostatnia nanosekunda dnia). Ostatni punkt przypada na `endedAt` dla sprintu odczytanego jako zakończony lub na chwilę zapamiętaną przed odczytem sprintu aktywnego. Granice uwzględniają zdarzenia o dokładnie tym samym czasie. Jeżeli start i koniec wypadają w tej samej chwili, punkt startowy poprzedza punkt stanu końcowego o tym samym znaczniku.
- `stopSprint` ustala `endedAt` przed zatwierdzeniem transakcji. Jeśli serwis zapamięta chwilę odczytu po ustaleniu `endedAt`, a odczyt nastąpi jeszcze przed zatwierdzeniem, sprint jest widoczny jako aktywny i ostatni punkt może wypaść po `endedAt`. Gdy zakończenie jest już widoczne dla odczytu, granicą wykresu jest zapisane `endedAt`.
- Kalkulator metryk odtwarza zdarzenia w kolejności czasu i identyfikatora. Dodanie zadania zwiększa pozostałą pracę o estymację z chwili dodania, ukończenie i usunięcie nieukończonego zadania ją zmniejszają. Usunięcie ukończonego zadania odejmuje tę samą wartość od zakresu i ukończonej pracy, więc pozostała praca się nie zmienia. Ponowne dodanie rozpoczyna przypisanie z własną estymacją. Brakujące i ujemne estymacje dają 0 punktów.
- Przy dostępnej historii sprintu bez zadań z estymacją punkty istnieją, a pozostała praca wynosi 0.
- Brak wiarygodnej migawki początkowej, brak rzeczywistych granic czasu lub wykryta niespójność dają pustą listę i `historyAvailable=false`. Przykładowo `COMPLETED` bez zdarzenia wejścia do zakresu może oznaczać brak `COMMITTED`, więc także punkt startowy i punkty sprzed wykrycia luki mogą być zaniżone. Ta sama odpowiedź dotyczy pustego sprintu bez `COMMITTED`, którego dziennik nie pozwala odróżnić od sprintu bez historii. Dziennik może nie ujawnić luk, które nie pozostawiają wykrywalnej niespójności.
- Obowiązują zasady dostępu i błędów raportu sprintu. Nieistniejący sprint daje 404, użytkownik spoza projektu dostaje 403, a sprint przed uruchomieniem daje 409.

### 4.4. Burnup (WF-4)

- **[WYMAGANIE]** Każdy punkt ma znacznik czasu i skumulowaną estymację ukończonej pracy, a także całkowity zakres, jeśli da się go wiarygodnie ustalić. Punkty są chronologiczne.
- **[WYMAGANIE]** Praca ukończona nie obejmuje zadań spoza wskazanego sprintu. Pola i jednostki są jednoznacznie opisane, a działanie pokryte testami.
- **[UZGODNIONE]** Zakres i praca ukończona wynikają z dziennika zdarzeń. Sprint bez historii ma `historyAvailable=false`.
- **[WYMAGANIE]** Bez historii zmian nie sugerujemy zmian zakresu, których aplikacja nie zapisała.

#### Obliczanie burnup w zadaniu #106

- `GET /api/report/sprint/{sprintID}/burnup` zwraca `sprintID`, jednostkę `STORY_POINTS`, `historyAvailable` i listę `points`. Każdy punkt zawiera `timestamp` (ISO-8601, UTC) oraz `completedPoints` i `scopePoints` (obie sumy typu `Long`).
- Punkty wynikają z tych samych migawek co w burndown (sekcja 4.3). W punkcie startowym zakres pochodzi z `COMMITTED`, a praca ukończona wynosi 0. Kolejne punkty pokazują stan na koniec dnia UTC, do `endedAt` włącznie dla zakończonego sprintu lub do chwili zapamiętanej przed odczytem sprintu aktywnego. Obowiązuje to samo ograniczenie podczas równoległego zakończenia sprintu.
- `completedPoints` to suma estymacji z wejścia do zakresu dla ukończonych zadań, które nadal są w zakresie w chwili punktu. `scopePoints` jest sumą estymacji wszystkich zadań w tym zakresie. `ADDED` zwiększa zakres, `COMPLETED` zwiększa pracę ukończoną, a `REMOVED` zmniejsza zakres i również pracę ukończoną, jeśli zadanie było ukończone (D3). Ponowne dodanie rozpoczyna nowe przypisanie z estymacją z `ADDED`. Brakujące i ujemne estymacje dają 0 punktów.
- Brak wiarygodnej historii lub wykryta niespójność dziennika daje pustą listę i `historyAvailable=false` (D11). Endpoint zwraca punkty tylko wtedy, gdy można wyznaczyć obie sumy.
- Kontrola dostępu i odpowiedzi 403, 404 oraz 409 są takie same jak w burndown.

### 4.5. Przypadki brzegowe (WNF-4)

- **[WYMAGANIE]** Wyniki są deterministyczne dla tego samego stanu danych. Raporty nie łączą zadań z różnych sprintów ani projektów.
- **[PROPOZYCJA]** Pusty sprint: liczniki i sumy punktów wynoszą 0.
- **[PROPOZYCJA]** Brak sprintów spełniających warunki: pusta lista `sprints`.
- Metryki, których nie da się wiarygodnie odtworzyć, zwracają `null` (D11) — uzgodnione z Oleksandrem w komentarzu do #172.
- Przy obliczeniach ujemna estymacja jest traktowana jak 0, także wartość już zapisana w zdarzeniach (D20) — uzgodnione z Oleksandrem w komentarzu do #172. Nowe ujemne wartości są odrzucane przy zapisie zadania z kodem 400 (#99).

## 5. Zestawienie, filtry i CSV

### 5.1. Zestawienie sprintów (WF-5)

- **[WYMAGANIE]** Dla każdego sprintu projektu: identyfikator i nazwa, daty rozpoczęcia i zakończenia, liczba ukończonych i nieukończonych zadań, velocity. Sprinty bez ukończonych zadań też występują. Kolejność jest stabilna i udokumentowana, a nieistniejący projekt obsłużony.
- **[UZGODNIONE]** Zestawienie obejmuje sprinty uruchomione (aktywne i zakończone) z polem `status`.
- **[UZGODNIONE]** Sortowanie rosnąco po `startedAt`, następnie po identyfikatorze.
- **[PROPOZYCJA]** Nieistniejący projekt: 404.

### 5.2. Filtry (WF-6)

- **[WYMAGANIE]** Filtrowanie co najmniej po projekcie i przedziale dat. Parametry są walidowane, błędny przedział daje czytelny błąd, a dane innych projektów nie są zwracane. Reguła jest udokumentowana i przetestowana.
- **[UZGODNIONE]** Filtr obejmuje sprinty nachodzące na przedział [`from`, `to`]. Sprint aktywny trwa do chwili bieżącej.
- **[PROPOZYCJA]** Zły format daty albo `from` późniejsze niż `to`: 400.

#### Reguła filtra w zadaniu #108

Rozstrzyga D16. Przyjęte w implementacji (#108), do potwierdzenia przez zespół.

- `from` i `to` to dni kalendarzowe UTC w formacie `YYYY-MM-DD`: dokładnie cztery cyfry roku, bez znaku i bez roku rozszerzonego, więc `-0001-01-01` i `+10000-01-01` dają 400. Oba parametry są opcjonalne, a brak jednego zostawia tę stronę przedziału otwartą. Bez obu parametrów zestawienie jest takie samo jak w #107.
- Obie granice są włączne: `from` zaczyna się o 00:00 UTC, `to` kończy o 23:59:59.999999999 UTC.
- Sprint wchodzi do wyniku, gdy `startedAt ≤ koniec dnia to` i `koniec sprintu ≥ początek dnia from`. Koniec zakończonego sprintu to `endedAt`, a aktywnego chwila bieżąca.
- Sprint bez `startedAt` (starsze dane) wchodzi tylko wtedy, gdy nie podano żadnej granicy, bo nie da się go umieścić w czasie.
- Filtr nie zmienia kolejności (5.1) ani nie dodaje zapytań: sprinty są filtrowane po odczycie, a zdarzenia czytane jednym zapytaniem tylko dla pasujących sprintów.
- Parametry są sprawdzane przed odczytem projektu, więc zły parametr daje 400 także dla nieistniejącego projektu.
- Komunikaty 400: `Invalid date 'from': 'abc'. Expected format YYYY-MM-DD` oraz `'from' (2026-12-01) must not be later than 'to' (2026-11-01)`. Format odpowiedzi to wspólny format błędu z #99 (`timestamp`, `status`, `error`, `message`, `path`), opisany w `docs/error-handling.md`.

Przykłady dla `from=2026-11-01&to=2026-11-30`:

| Sprint | Wynik | Powód |
|---|---|---|
| 18.10 – 1.11 16:00 | tak | kończy się w dniu `from` |
| 18.10 – 31.10 23:59:59 | nie | kończy się przed początkiem dnia `from` |
| 30.11 08:00 – 14.12 | tak | zaczyna się w dniu `to` |
| 1.12 00:00 – 14.12 | nie | zaczyna się po końcu dnia `to` |
| 25.10 – 10.12 | tak | obejmuje cały przedział |
| aktywny od 20.11 | tak | trwa do chwili bieżącej |

### 5.3. Eksport CSV (WF-7)

- **[WYMAGANIE]** Kolumny: identyfikator projektu, identyfikator sprintu, nazwa, daty rozpoczęcia i zakończenia, liczba ukończonych i nieukończonych zadań, velocity.
- **[WYMAGANIE]** Eksport respektuje te same filtry co zestawienie, ma wiersz nagłówka, poprawnie escapuje separator, cudzysłów i nową linię, ma właściwy typ treści i nazwę pliku. Puste zestawienie daje przewidywalny wynik.
- **[PROPOZYCJA]** Escapowanie według RFC 4180, `Content-Type: text/csv; charset=UTF-8`, `Content-Disposition: attachment`. Puste zestawienie: sam nagłówek.
- **[PROPOZYCJA]** Nazwy kolumn: `projectID`, `sprintID`, `sprintName`, `startedAt`, `endedAt`, `completedIssueCount`, `uncompletedIssueCount`, `velocity`.

#### Format pliku w zadaniu #109

Rozstrzyga D15. Przyjęte w implementacji (#109), do potwierdzenia przez zespół.

- `GET /api/report/project/{projectID}/sprints/export?from=&to=` zapisuje wynik `SprintComparisonService.compare(projectID, filter)`. Dostęp, filtr (5.2), kolejność i metryki są więc takie same jak w zestawieniu, a eksport niczego nie liczy sam.
- Separator to przecinek, a każdy wiersz, także ostatni, kończy się CRLF. Pole z przecinkiem, cudzysłowem, CR lub LF jest w cudzysłowach, a cudzysłów w środku jest podwojony (RFC 4180). Escapowanie jest własne (`CsvWriter`), bez dodatkowej biblioteki.
- Nagłówek: `projectID,sprintID,sprintName,startedAt,endedAt,completedIssueCount,uncompletedIssueCount,velocity`. Puste zestawienie daje sam nagłówek.
- Daty w ISO-8601 UTC (`2026-11-02T08:00:00Z`). Brak wartości, np. `endedAt` sprintu aktywnego albo metryka sprintu bez historii, daje puste pole.
- `Content-Type: text/csv;charset=UTF-8`, bez BOM. `Content-Disposition: attachment; filename="sprints-project-{projectID}.csv"`.
- Błędy 400, 403 i 404 są takie same jak w zestawieniu i wracają jako JSON.

## 6. Endpointy, kody odpowiedzi i uprawnienia

**[PROPOZYCJA]** Osobny kontroler `/api/report/...`.

| Zadanie | Metoda i adres | Odpowiedź 200 | Błędy |
|---|---|---|---|
| 07 | `GET /api/report/sprint/{sprintID}` | `SprintReportDTO` | 403, 404, 409 |
| 09 | `GET /api/report/sprint/{sprintID}/burndown` | `BurndownDTO` | 403, 404, 409 (D12) |
| 10 | `GET /api/report/sprint/{sprintID}/burnup` | `BurnupDTO` | 403, 404, 409 (D12) |
| 11, 12 | `GET /api/report/project/{projectID}/sprints?from=&to=` | `SprintComparisonDTO` | 400, 403, 404 |
| 13 | `GET /api/report/project/{projectID}/sprints/export?from=&to=` | plik CSV | 400, 403, 404 |

- **[PROPOZYCJA]** Kody: 400 niepoprawne parametry, 403 brak uprawnień, 404 brak zasobu, 409 sprint jeszcze nieuruchomiony.
- **[PROPOZYCJA]** Raporty są dostępne dla uczestników projektu; pozostali dostają 403 (D17).
- Format błędów z zadania 03 (#99): `timestamp`, `status`, `error`, `message`, `path` (D21) — przyjęte w implementacji (#99), do potwierdzenia przez zespół. Szczegóły: `docs/error-handling.md`.
- **[WYMAGANIE]** Błędy są czytelne, bez stosu wywołań i szczegółów wewnętrznych. Odpowiedzi JSON mają spójną strukturę (WNF-6).

## 7. Kontrakt DTO

**[PROPOZYCJA]** Identyfikatory i liczniki mają typ `Integer`, znaczniki czasu `Instant` (ISO-8601, UTC), a daty `LocalDate`. Znak `?` oznacza, że pole może być `null`.

Wszystkie sumy punktów (zakres, ukończone punkty, pozostałe punkty, velocity itp.) mają typ `Long` w raporcie, zestawieniu, burndown, burnup, porównaniu sprintów i eksporcie CSV — uzgodnione z RomanFisher. Typ pojedynczej estymacji zadania jest zgodny z encją.

| DTO | Pola |
|---|---|
| `SprintReportDTO` | `sprintID`, `sprintName`, `projectID`, `status`, `startedAt?`, `endedAt?`, `initialIssueCount?`, `completedIssueCount?`, `uncompletedIssueCount?`, `velocity?`, `uncompletedPoints?`, `unit`, `historyAvailable` |
| `BurndownDTO` | `sprintID`, `unit`, `historyAvailable`, `points: List<BurndownPointDTO>` |
| `BurndownPointDTO` | `timestamp`, `remainingPoints` |
| `BurnupDTO` | `sprintID`, `unit`, `historyAvailable`, `points: List<BurnupPointDTO>` |
| `BurnupPointDTO` | `timestamp`, `completedPoints`, `scopePoints` |
| `SprintComparisonDTO` | `projectID`, `unit`, `sprints: List<SprintSummaryDTO>` |
| `SprintSummaryDTO` | `sprintID`, `sprintName`, `status`, `startedAt?`, `endedAt?`, `completedIssueCount?`, `uncompletedIssueCount?`, `velocity?`, `historyAvailable` |
| `SprintFilter` | `from?` (`LocalDate`), `to?` (`LocalDate`) |

Znaczenie pól:

| Pole | Znaczenie |
|---|---|
| `status` | `ACTIVE` albo `COMPLETED` (D13) |
| `unit` | `STORY_POINTS` |
| `historyAvailable` | W raporcie #103 oznacza dostępność zapisu `COMMITTED`. Nieodtwarzalne metryki mają wartość `null` — uzgodnione z Oleksandrem w komentarzu do #172. W burndown i burnup flaga oznacza możliwość wyznaczenia serii (D11). Dla burndown przyjęte w implementacji (PR #179), do potwierdzenia przez zespół. |
| `endedAt` | `null` dla sprintu aktywnego |
| `initialIssueCount` | liczba zadań w zakresie na starcie sprintu |
| `completedIssueCount`, `uncompletedIssueCount` | liczba zadań ukończonych i nieukończonych (D9) |
| `velocity`, `uncompletedPoints` | suma story points zadań ukończonych i nieukończonych |
| `timestamp` | chwila, której dotyczy punkt wykresu (D14) |
| `remainingPoints` | pozostała praca w story points |
| `completedPoints` | suma story points ukończonych zadań, które nadal należą do zakresu w chwili danego punktu |
| `scopePoints` | całkowity zakres sprintu w danej chwili, w story points. Każdy zwrócony punkt zawiera wartość `Long`. Jeśli zakresu nie da się wiarygodnie odtworzyć, burnup zwraca pustą serię (D11). |

W CSV kolumna `projectID` pochodzi z `SprintComparisonDTO.projectID`.

Źródło estymacji w `velocity` i `uncompletedPoints` (D2) oraz warunek `historyAvailable` (D11) — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. Kontrakt DTO pozostaje propozycją, do potwierdzenia.

## 8. Sygnatury serwisów i wykonawcy

**[PROPOZYCJA]**

| Zadanie | Wykonawca | Interfejs i metoda |
|---|---|---|
| 06 (dane dla 07–11) | RomanFisher | `SprintEventReader.findBySprintIDs(Collection<Integer> sprintIDs): List<SprintIssueEvent>` |
| 07 (#103) | OleksandrPyrlyk | `SprintReportService.getSprintReport(Integer sprintID): SprintReportDTO` |
| 08 (#104) | OleksandrPyrlyk | `SprintMetricsService.calculate(List<SprintIssueEvent> events): SprintMetrics` |
| 09 (#105) | s101749-droid | `BurndownService.getBurndown(Integer sprintID): BurndownDTO` |
| 10 (#106) | s101749-droid | `BurnupService.getBurnup(Integer sprintID): BurnupDTO` |
| 11, 12 (#107, #108) | s101747-pl | `SprintComparisonService.compare(Integer projectID, SprintFilter filter): SprintComparisonDTO` |
| 13 (#109) | s101747-pl | `SprintCsvExportService.export(Integer projectID, SprintFilter filter): byte[]` |

- `SprintEventReader` zwraca zdarzenia rosnąco po czasie, jednym zapytaniem (WNF-5).
- `SprintIssueEvent`: `sprintID`, `issueID`, `type`, `estimation`, `occurredAt`. Dla `REMOVED` i `COMPLETED` estymacja pochodzi z wejścia do zakresu (D2).
- `SprintEventReader.findBySprintIDs` i pola `SprintIssueEvent` — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół.
- `SprintMetrics`: `initialIssueCount`, `completedIssueCount`, `uncompletedIssueCount`, `velocity`, `uncompletedPoints`.
- Zestawienie pobiera zdarzenia wszystkich sprintów naraz, grupuje je i dopiero wtedy woła `SprintMetricsService`.
- Eksport CSV korzysta z wyniku `SprintComparisonService`, więc filtry są wspólne.
- Serwisy analityczne zwracają 400, 403, 404 i 409 przez `ResponseStatusException`; `GlobalExceptionHandler` z zadania 03 (#99) nadaje im wspólny format błędu.
- Kontrolery nie zawierają obliczeń (WNF-2).
- Sygnatura `SprintMetricsService` zakłada liczenie ze zdarzeń (D1).

## 9. Ograniczenia i kwestie do ustalenia

### Ograniczenia

- Sprinty zakończone przed wdrożeniem zostały skasowane przez wcześniejsze `stopSprint`; nie da się ich odtworzyć.
- Sprzed wdrożenia nie ma historii zmian statusów ani zakresu. Sprint aktywny w chwili wdrożenia dziennika nie ma zdarzeń `COMMITTED`.
- Sprint zakończony po wdrożeniu PR #173, a przed wdrożeniem PR #174, nie zachowuje składu.
- Zmiana estymacji po wejściu zadania do zakresu nie wpływa na raport tego sprintu.
- Zadania z innego projektu lub o statusie `DONE`, dodane do sprintów przed PR #174, nie są poprawiane, a sprint z nimi się nie uruchomi.
- Ujemna estymacja jest odrzucana przy zapisie zadania (#99), ale wartości zapisane wcześniej mogą pozostać w bazie i w zdarzeniach; w obliczeniach są traktowane jak 0 (D20).

### Kwestie do ustalenia i potwierdzenia

**[DO USTALENIA]** Przy kwestii otwartej podana jest propozycja, nie decyzja. Dopisek „przyjęte w implementacji” oznacza rozwiązanie z kodu, które zespół ma jeszcze potwierdzić.

| Nr | Kwestia | Propozycja lub przyjęte rozwiązanie |
|---|---|---|
| D1 | #104 liczy velocity z zadań przypisanych do sprintu w statusie `DONE`, a koncepcja z #100 opiera historię i skład sprintu na dzienniku. Wyniki mogą się różnić. | Liczyć z dziennika: po zakończeniu sprintu zadania są od niego odpięte. Samo obliczanie należy do zadania 08 (#104) — przyjęte w implementacji (PR #173 i #174), do potwierdzenia przez zespół. |
| D2 | Inna estymacja przy wejściu do zakresu i przy ukończeniu: pozostała praca nie spada do zera albo wychodzi ujemna. | Jedna wartość, z wejścia do zakresu: `REMOVED` i `COMPLETED` kopiują ją z ostatniego `COMMITTED` lub `ADDED`. Zmienia to ustalenie pomocnicze o wartości z chwili zdarzenia — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. |
| D3 | Usunięcie zadania `DONE` ze sprintu. | Zapisać `REMOVED`; przy liczeniu odjąć z zakresu i z pracy ukończonej. Usunięcie zadania przez sprint, do którego nie należy, jest odrzucane — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. |
| D4 | Usunięcie zadania z systemu w trakcie sprintu (#102 nie wymienia `deleteIssue`). | `deleteIssue` zadania w aktywnym sprincie zapisuje `REMOVED` dla sprintu, do którego zadanie należy; dziennik przechowuje identyfikatory bez kluczy obcych — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. |
| D5 | Zmiany w zakończonym sprincie (zadania, edycja, kasowanie). | Ponowne uruchomienie i dodanie zadania są odrzucane z kodem 409 — przyjęte w implementacji (PR #173, kod 409 z #99), do potwierdzenia przez zespół. Otwarte: edycja i usuwanie zakończonego sprintu. |
| D6 | Zdarzenia przed startem sprintu. | Zdarzenia powstają tylko dla aktywnego sprintu; stan na starcie to `COMMITTED` — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. |
| D7 | Dodanie do sprintu zadania, które już jest `DONE` (API na to pozwala). | Do sprintu nie można dodać zadania o statusie `DONE` — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. |
| D8 | Czy zadania `DONE` zostają przypięte do zakończonego sprintu. | Zadania `DONE` są odpinane przy zakończeniu jak dotąd; skład sprintu wynika z dziennika — przyjęte w implementacji (PR #173 i #174), do potwierdzenia przez zespół. |
| D9 | Liczniki przy zmianach zakresu. | Początkowa = `COMMITTED`; ukończone i nieukończone z zakresu na końcu, bez usuniętych. |
| D10 | Reguła 2 w WF-3 mówi „początkowa minus ukończona”, a koncepcja „zakres w chwili t minus ukończona”. | Burndown stosuje zakres w chwili t. Przy stałym zakresie obie reguły dają ten sam wynik, a przy zmianie zakresu wykres uwzględnia dodanie i usunięcie zadań w dniu zdarzenia. Przyjęte w implementacji (PR #179), do potwierdzenia przez zespół. |
| D11 | Brak lub niepełna historia sprintu i znaczenie `historyAvailable` w raportach i na wykresach. | Kontrakt używa jednego pola `historyAvailable`. W raporcie #103 co najmniej jedno `COMMITTED` daje `historyAvailable=true` — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. Metryki, których nie da się wiarygodnie odtworzyć, mają wartość `null` — uzgodnione z Oleksandrem w komentarzu do #172. W burndown i burnup flaga oznacza możliwość wyznaczenia serii. Burndown przy braku podstaw do jej odtworzenia zwraca pustą listę i `historyAvailable=false` (sekcja 4.3) — przyjęte w implementacji (PR #179), do potwierdzenia przez zespół. Burnup stosuje tę samą regułę (sekcja 4.4). |
| D12 | Burndown i burnup sprintu nieuruchomionego. | Oba endpointy zwracają 409, jak raport — przyjęte w implementacji burndown (PR #179) i zastosowane w burnup (#106). |
| D13 | Wartości `status` i raport sprintu aktywnego. | `ACTIVE`, `COMPLETED`; raport aktywnego dozwolony. |
| D14 | Format punktów wykresu, bieżący dzień sprintu aktywnego, powtarzalność wyniku (WNF-4). | Burndown zwraca `timestamp` dla startu, końców dni UTC i ostatniej chwili okresu. Dla sprintu aktywnego używa wstrzykiwanego zegara (sekcja 4.3) — przyjęte w implementacji (PR #179), do potwierdzenia przez zespół. Burnup stosuje te same znaczniki czasu (#106). |
| D15 | CSV: separator, nazwy nagłówków, nazwa pliku, puste daty, BOM. | Przecinek i CRLF (RFC 4180); nagłówki jak pola DTO; pusta wartość dla braku daty lub metryki; plik `sprints-project-{projectID}.csv`, UTF-8 bez BOM — przyjęte w implementacji (#109), do potwierdzenia przez zespół. Szczegóły: sekcja 5.3. |
| D16 | Filtr dat: data czy data z godziną, granice, tylko `from` albo tylko `to`, sprinty bez `startedAt` i ich miejsce w kolejności. | Daty UTC (`YYYY-MM-DD`), granice włącznie, oba parametry opcjonalne; sprinty bez `startedAt` poza filtrem, a bez filtra na końcu listy — przyjęte w implementacji (#108), do potwierdzenia przez zespół. Reguła: sekcja 5.2. |
| D17 | Uprawnienia do raportów. Członek dodany po e-mailu nie jest dziś rozpoznawany, bo liczy się login. | Uczestnicy projektu, inni 403. |
| D18 | Kto naprawia błędy bez przypisanego Issue: zadanie z innego projektu można dodać do sprintu (WNF-4); brak kontroli członkostwa w istniejących endpointach; usunięcie projektu, którego sprint ma zadania, kończy się błędem. | Zadanie z innego projektu: przejęte przez zadanie 06, dodanie jest odrzucane — przyjęte w implementacji (PR #174), do potwierdzenia przez zespół. Otwarte, bez propozycji: kontrola członkostwa i usuwanie projektu ze sprintem z zadaniami. |
| D19 | Nazwy pól: `sprintID` jak w kodzie czy `sprintId` jak w opisach #103–#109. | `sprintID`, `projectID`. |
| D20 | Ujemna estymacja jest dziś przyjmowana. | Przy obliczeniach traktowana jak 0, także w zapisanych zdarzeniach — uzgodnione z Oleksandrem w komentarzu do #172. Nowe ujemne wartości są odrzucane przy zapisie zadania z kodem 400 — przyjęte w implementacji (#99), do potwierdzenia przez zespół. |
| D21 | Nazwy pól błędu i klasy wyjątków. | Pola `timestamp`, `status`, `error`, `message`, `path`; wyjątki `ResourceNotFoundException` (404), `InvalidRequestException` (400), `ForbiddenOperationException` (403), `BusinessRuleViolationException` (409) — przyjęte w implementacji (#99), do potwierdzenia przez zespół. Szczegóły: `docs/error-handling.md`. |

## 10. Powiązanie z wymaganiami

| Wymaganie | Sekcje | Do ustalenia lub potwierdzenia |
|---|---|---|
| WF-1 | 4.1, 6, 7, 8 | D9, D11, D13 |
| WF-2 | 2, 4.2, 8 | D1, D2, D7, D8 |
| WF-3 | 3, 4.3, 6, 7, 8 | D2, D3, D4, D10, D12, D14, D20 |
| WF-4 | 3, 4.4, 6, 7, 8 | D3, D4, D12, D14 |
| WF-5 | 5.1, 6, 7, 8 | D13, D19 |
| WF-6 | 5.2, 6, 7, 8 | D16 |
| WF-7 | 5.3, 6, 8 | D15 |
| WNF-4 | 3, 4.5, 9 | D5, D6, D14, D18, D20 |
| WNF-6 | 2, 5, 6, 7 | D17, D19, D21 |
