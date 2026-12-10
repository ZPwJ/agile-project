# Poprawki po review projektu (termin: 2026-12-10)

## Uwagi prowadzącego

1. Estymacja jako `Integer` → klasa z dobraną jednostką. Wiele jednostek jak w dużych frameworkach nie było oczekiwane.
2. Nieprzemyślana struktura katalogów: pakiet `resource` z całą treścią, a część (`exception`, `config`, `utils`) wyniesiona wyżej.
3. Ubogie testy.
4. W testach serwisowych niepotrzebne podnoszenie kontekstu Springa (`@SpringBootTest`).
5. Zastrzeganie dostępu pakietowego do klas: dobra modularyzacja = klasy bez modyfikatora dostępu.
6. Historii issue nie prowadzi się ręcznie (`IssueHistory`), tylko frameworkiem audytującym, np. Hibernate Envers.

## Podział

| # | Zadanie | Osoba | Zablokowane przez |
|---|---|---|---|
| 01 | Pakiety po funkcjonalności + dostęp pakietowy | Dominik (z Claude) | – |
| 02 | Testy serwisowe na Mockito bez Springa | Dominik | 01 |
| 03 | `IssueHistory` → Hibernate Envers | ksiek-14 | 01 |
| 04 | Estymacja jako value object z jednostką | davidoss02 | 01 (część w encji/analityce: 03) |
| 05 | Brakujące testy | Dominik | 01, 03, 04 |

Podział wynika z dotychczasowych commitów: ksiek-14 napisał `IssueHistory` i migracje Flyway, davidoss02 porównanie sprintów i CSV (sumowanie `remainingEstimation`), a Dominik obsługę błędów, raport sprintu, testy i JaCoCo.

## Ustalenia wspólne

- Numery migracji: **V5 = Envers (03)**, **V6 = estymacja (04)**.
- Kolejność merge'y do `feature/i1s-7_2-g3`: 01 → 03 → 04 (po rebase) → 02/05.
- Po każdym merge'u `mvn verify` musi przejść z progiem JaCoCo 75%.
- Sprawdzian o połowie dnia: 03 mówi, czy odczyt historii z Enversa w analityce działa.

## Co jeszcze zmienia się w projekcie (poza samym kodem z uwag)

### Konfiguracja buildu (`pom.xml`)
- **Nowa zależność:** `org.hibernate.orm:hibernate-envers` (03).
- **Wykluczenia JaCoCo:** teraz `io/github/student/agile/config/**` i `security/**`. Po przeniesieniu `config` do `common/config` (01) ścieżka przestanie pasować, klasy konfiguracyjne wejdą do pokrycia i próg 75% może spaść. Trzeba zaktualizować ścieżkę w 01.

### Baza danych (Flyway)
- **V5 (03):** tabele `revinfo` i `issue_aud`, `drop table issue_history`. Historia sprintów sprzed migracji przepada. Raporty, burndown i burnup dla starych sprintów przejdą w tryb „brak historii”, który już jest obsłużony.
- **V6 (04):** kolumna `estimation_unit` w `issue` i `issue_aud`, istniejące wiersze dostają `STORY_POINTS`.
- `src/test/resources/data.sql` i dane demo: dopisać jednostkę estymacji, jeśli wstawiają issue z estymacją.
- `application.yml` (main i test): właściwości Enversa, np. `org.hibernate.envers.store_data_at_delete: true`.

### API (zmiana kontraktu)
- **Request i response issue:** `estimation` przestaje być liczbą i staje się obiektem `{ "value": 5, "unit": "STORY_POINTS" }` (04). To zmiana niekompatybilna wstecz. Trzeba poprawić `client/http/*.http` i przykłady w README.
- **Raport, porównanie, burndown, burnup:** sumy estymacji zostają liczbami, ale dochodzi informacja o jednostce. CSV porównania może dostać kolumnę `estimationUnit` (decyzja w 04).
- Ścieżki endpointów się nie zmieniają.

### Dokumentacja (`README.md`)
- **Fragmenty o źródle danych:** około 6 miejsc mówi „computed from `issue_history`” i „data from before `V3`”. Po 03 źródłem są rewizje Enversa, a granicą „brak historii” migracja V5 (03).
- **Przykłady JSON** z `estimation` i `remainingEstimation`, opis jednostki estymacji (04).
- **Sekcja o JaCoCo:** nowe ścieżki wykluczonych pakietów (01).
- **Nowy krótki opis struktury pakietów** i zasady „public tylko na granicy modułu” (01).

### Testy i struktura testów
- **Pakiety testów** odpowiadają nowym pakietom kodu. Folder `service/` znika, testy integracyjne mogą zostać w `integration/` (01).
- **Buildery** (`IssueBuilder` i inne) przechodzą na `Estimation` (04).
- **`TestConfiguration`:** sprawdzić, czy po 02 nadal jest potrzebna, bo testy jednostkowe nie podnoszą kontekstu.
- **`IssueHistoryServiceTest`** zostaje usunięty, a w jego miejsce wchodzi test audytu Enversa (03).

### Usuwane klasy
- `IssueHistory`, `IssueHistoryRepository`, `IssueHistoryService`, `IssueHistoryServiceImpl` (03).
- Prawdopodobnie `MonotonicClock` (03, jeśli rewizja w transakcji wystarczy przy zamykaniu sprintu).
- Pakiet `resource` w całości (01).

### Czego NIE zmieniamy
- Logiki biznesowej sprintów, uprawnień i obsługi błędów: tylko przenosiny.
- Ścieżek REST i bezpieczeństwa (Keycloak, JWT).
- Spring Modulith i ArchUnit: nie dodajemy, za mało czasu.
