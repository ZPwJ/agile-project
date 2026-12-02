# WF-2 — serwis metryk sprintu i scenariusze testowe

Zadanie #104 obejmuje wspólne obliczenia dla raportu, zestawienia i eksportu CSV. Poniższe scenariusze pozwalają przygotować testy jednostkowe niezależnie od formatu dziennika.

## Struktura serwisu

- `SprintMetricsService` w pakiecie `io.github.student.agile.resource.service` przyjmuje stan pojedynczego sprintu. Wywołujący przekazuje wiarygodność zakresu na moment raportowania, znaną początkową liczbę zadań lub `null`, mapę estymacji z ostatniego wejścia do zakresu oraz zbiór identyfikatorów ukończonych zadań.
- `SprintMetricsServiceImpl` odpowiada za deterministyczne obliczenia na przekazanym stanie sprintu. Pobranie danych, rozpoznanie stanu cyklu życia i obsługa HTTP należą do serwisów wywołujących.
- `SprintMetrics` przenosi początkową liczbę zadań, liczbę ukończonych i nieukończonych zadań, velocity i sumę nieukończonych punktów. Każda nieodtwarzalna metryka ma wartość `null`. Liczniki mają typ `Integer`, a sumy punktów mają typ `Long` zgodnie z sekcją 7 kontraktu.
- Raport #103 i zestawienie #107 korzystają z tej samej kalkulacji. Zestawienie przekazuje dane każdego sprintu osobno. Eksport #109 korzysta z wyniku zestawienia wraz z filtrem #108.

## Scenariusze z ustalonym wynikiem

Każdy scenariusz zakłada wiarygodny stan jednego sprintu. Wartości estymacji pozostają takie same przez cały scenariusz, dzięki czemu oczekiwania są wspólne dla obu rozważanych źródeł estymacji.

| Scenariusz | Dane | Oczekiwana asercja |
|---|---|---|
| Pusty zakres | Wiarygodny stan bez zadań | Velocity wynosi 0. Przypadek dotyczy kalkulatora, ponieważ start pustego sprintu jest odrzucany przez aplikację. |
| Same zadania nieukończone | `TO_DO` z 3 punktami i `IN_PROGRESS` z 5 punktami | Velocity wynosi 0. |
| Brak estymacji | Zadanie `DONE` bez estymacji i zadanie nieukończone bez estymacji | Kalkulacja kończy się poprawnie, a velocity wynosi 0. |
| Przypadek mieszany | Zadania `DONE` z 3 i 5 punktami, zadanie `DONE` bez estymacji i zadanie nieukończone z 8 punktami | Velocity wynosi 8. |
| Powtarzalność | Dwukrotna kalkulacja na tych samych danych przypadku mieszanego | Oba wyniki są równe i mają velocity 8. |
| Izolacja sprintów | Sprint A ma zadanie `DONE` za 3 punkty, sprint B za 8 punktów | Zestawienie przekazuje dane osobno. Wyniki wynoszą odpowiednio 3 i 8. |

Pierwsze pięć przypadków należy do testów jednostkowych kalkulatora. Izolacja sprintów należy do testów zestawienia, a zgodność velocity między raportem, zestawieniem i CSV do #111.

## Scenariusze kalkulacji i integracji

| Scenariusz | Oczekiwana asercja lub pozostała zależność |
|---|---|
| Estymacja zmienia się z 5 na 8 przed ukończeniem | Konsument dziennika przekazuje estymację 5 z wejścia do zakresu. |
| Zadanie `DONE` zostaje usunięte przed końcem sprintu | Konsument usuwa zadanie z zakresu. Kalkulator pomija jego identyfikator przy liczeniu ukończonych zadań. |
| Zadanie nieukończone jest usuwane i ponownie dodawane | Konsument przekazuje estymację z nowego wejścia. |
| Sprint rozpoczął się bez zapisu migawki albo historia ma rozpoznaną lukę | Konsument przekazuje `null` dla nieznanej początkowej liczby zadań i niezależnie ocenia zakres na moment raportowania. Jeżeli ten zakres jest niewiarygodny, pozostałe metryki zwracają `null`. Wykrywanie luk zależy od danych udostępnionych przez dziennik. |
| Zdarzenia występują przed, w chwili i po `endedAt` | Serwis uwzględnia zdarzenia do `endedAt` włącznie. Test sprawdza również odrzucenie zdarzeń obcego sprintu. |
| Dziennik zawiera ujemną estymację | Kalkulator liczy 0 punktów. Zadanie wciąż jest wliczane do odpowiedniego licznika. |
| Migawka zawiera starsze niespójne przypisanie | Potrzebna jest walidacja migawki lub wiarygodny znacznik umożliwiający zwrócenie nieznanych metryk. |

Po scaleniu #174 serwis udostępnia `calculate(List<SprintIssueEvent>)` dla historii jednego sprintu ograniczonej do okresu raportowania, `calculate(Sprint)` dla odczytu pojedynczego sprintu i `calculate(Sprint, List<SprintIssueEvent>)` dla zdarzeń pobranych zbiorczo. Warianty przyjmujące sprint stosują granicę `endedAt`. #99 dotyczy odpowiedzi HTTP raportu i testów endpointów.
