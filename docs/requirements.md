# Wymagania projektu i macierz pokrycia

Źródło: „Projekt zaliczeniowy — Moduł analityczny i raportowania sprintów Scrum”, przedmiot „Zaawansowane programowanie w Javie”.
Dokument dzieli wymagania na punkty z ID i śledzi, który task je realizuje. Treść wymagań jest wierna źródłu, skrócona do listy. W razie rozbieżności wiąże oryginał.

Zespół liczy 5 osób, a źródło zakłada 3–4 — do potwierdzenia z prowadzącym.

## Jak pilnujemy wymagań

- Każdy task ma w tytule lub etykiecie ID wymagań (`WF-1`, `WNF-3`, `ODD-2` …).
- PR, który zmienia stan wymagania, aktualizuje [macierz pokrycia](#macierz-pokrycia) w tym samym PR.
- Wymaganie bez taska = `❌ luka`. Luka → nowy task na tablicy.
- Przed oddaniem: wszystkie wiersze macierzy `✅`, lista [Definition of Done](#definition-of-done) odhaczona.

Statusy: `✅` spełnione (zmergowane do `feature/I1S-7.7-g2`), `🟡` w toku (task/PR otwarty), `⬜` task jest, praca nie zaczęta, `❌` brak taska.

## Wymagania funkcjonalne

### WF-1. Raport podsumowujący sprint

Raport dla wskazanego sprintu zawiera co najmniej:

- WF-1.1 identyfikator sprintu i nazwę, jeśli dostępna;
- WF-1.2 identyfikator projektu;
- WF-1.3 datę rozpoczęcia i zakończenia sprintu, jeżeli są przechowywane;
- WF-1.4 **początkową** liczbę zadań w sprincie;
- WF-1.5 liczbę zadań ukończonych;
- WF-1.6 liczbę zadań nieukończonych;
- WF-1.7 sumę estymacji zadań ukończonych (velocity);
- WF-1.8 sumę estymacji zadań nieukończonych, jeżeli zadania mają estymacje.

Kryteria akceptacji:

- WF-1.A1 raport dotyczy wyłącznie wskazanego sprintu;
- WF-1.A2 wartości wyliczane z danych aplikacji;
- WF-1.A3 brak estymacji nie powoduje awarii endpointu;
- WF-1.A4 zachowanie dla zadań bez estymacji spójne i opisane w dokumentacji (np. liczone w liczbie zadań, nie zwiększają sumy punktów);
- WF-1.A5 nieistniejący sprint → odpowiedź błędu, np. HTTP 404.

### WF-2. Obliczanie velocity

Velocity = suma estymacji zadań ukończonych w sprincie.

- WF-2.A1 uwzględniane wyłącznie zadania przypisane do sprintu i uznane za ukończone;
- WF-2.A2 zadania nieukończone nie zwiększają velocity;
- WF-2.A3 zadanie bez estymacji nie powoduje błędu;
- WF-2.A4 definicja statusu końcowego jest udokumentowana;
- WF-2.A5 obliczenie przetestowane dla: sprintu bez zadań, sprintu z zadaniami nieukończonymi, zadań bez estymacji;
- WF-2.A6 udokumentowane, czy raport używa aktualnych estymacji czy historii; brak historii = opisane ograniczenie.

### WF-3. Dane do burndown chart

Uporządkowany zbiór punktów dla sprintu. Punkt zawiera co najmniej:

- WF-3.1 dzień lub znacznik czasu;
- WF-3.2 ilość pozostałej pracy;
- WF-3.3 jednostkę/skalę, jeśli nie wynika jednoznacznie z API.

Zasady obliczeń:

- WF-3.R1 praca początkowa = suma estymacji zadań w zakresie sprintu na jego początku, o ile dane pozwalają ją ustalić;
- WF-3.R2 pozostała praca = praca początkowa pomniejszona o estymację zadań ukończonych do danego momentu;
- WF-3.R3 punkty zwracane chronologicznie;
- WF-3.R4 brak historii → realistyczna, opisana strategia (historia zmian albo tylko punkty wyliczalne wiarygodnie). Zakaz wymyślonych danych.

Kryteria akceptacji:

- WF-3.A1 dane dla wskazanego sprintu;
- WF-3.A2 punkty chronologicznie;
- WF-3.A3 wartości nieujemne;
- WF-3.A4 sprint bez estymowanych zadań → zachowanie wg udokumentowanej reguły;
- WF-3.A5 zadania dodane/usunięte w trakcie sprintu: reguła opisana i stosowana konsekwentnie.

Backend nie renderuje wykresu, tylko udostępnia dane.

### WF-4. Dane do burnup chart

Punkt zawiera co najmniej:

- WF-4.1 dzień lub znacznik czasu;
- WF-4.2 skumulowaną estymację ukończonej pracy;
- WF-4.3 całkowity zakres pracy, jeśli da się go wiarygodnie ustalić;
- WF-4.4 udokumentowane traktowanie zmian zakresu; bez historii nie sugerujemy odtwarzania zmian zakresu.

Kryteria akceptacji:

- WF-4.A1 punkty chronologicznie;
- WF-4.A2 ukończona praca nie obejmuje zadań spoza sprintu;
- WF-4.A3 pola i jednostki jednoznacznie opisane;
- WF-4.A4 pokryte testami.

### WF-5. Porównanie sprintów

Zestawienie sprintów projektu, dla każdego sprintu co najmniej:

- WF-5.1 identyfikator i nazwa, jeśli dostępna;
- WF-5.2 data rozpoczęcia i zakończenia, jeśli dostępne;
- WF-5.3 liczba ukończonych zadań;
- WF-5.4 liczba nieukończonych zadań;
- WF-5.5 velocity.

Kryteria akceptacji:

- WF-5.A1 sprinty są przypisane do wskazanego projektu;
- WF-5.A2 stabilna, udokumentowana kolejność (np. od najstarszego);
- WF-5.A3 sprinty bez ukończonych zadań też w zestawieniu;
- WF-5.A4 nieistniejący projekt obsłużony wg dokumentacji API.

### WF-6. Filtrowanie raportów

Filtrowanie zestawień co najmniej po:

- WF-6.1 identyfikatorze projektu;
- WF-6.2 przedziale dat, o ile model ma daty;
- WF-6.3 jednoznaczna reguła filtra dat (start / koniec / nachodzenie na przedział), opisana i pokryta testami.

Kryteria akceptacji:

- WF-6.A1 parametry walidowane;
- WF-6.A2 niepoprawny przedział dat → czytelny błąd;
- WF-6.A3 wyniki spełniają warunki filtra;
- WF-6.A4 brak danych z innych projektów.

### WF-7. Eksport do CSV

Eksport raportu porównującego sprinty (WF-5) do pliku CSV z kolumnami co najmniej:

- WF-7.1 identyfikator projektu;
- WF-7.2 identyfikator sprintu;
- WF-7.3 nazwa sprintu, jeśli dostępna;
- WF-7.4 data rozpoczęcia i zakończenia, jeśli dostępne;
- WF-7.5 liczba ukończonych zadań;
- WF-7.6 liczba nieukończonych zadań;
- WF-7.7 velocity.

Kryteria akceptacji:

- WF-7.A1 eksport respektuje filtry zestawienia;
- WF-7.A2 wiersz nagłówka;
- WF-7.A3 escapowanie wartości z separatorem, cudzysłowem, nową linią zgodnie z CSV;
- WF-7.A4 odpowiedni `Content-Type` i nazwa pliku;
- WF-7.A5 puste zestawienie → przewidywalny wynik (np. sam nagłówek).

## Wymagania niefunkcjonalne

### WNF-1. Integracja z istniejącą aplikacją

- WNF-1.1 rozwiązanie działa w otrzymanej aplikacji Spring Boot, bez osobnej aplikacji;
- WNF-1.2 zmiany modelu danych odzwierciedlone w migracjach (lub innym mechanizmie aktualizacji schematu);
- WNF-1.3 nie usuwamy istniejących funkcji bez uzasadnienia w PR.

### WNF-2. Jakość i czytelność kodu

- WNF-2.1 podział na warstwy zgodny z architekturą;
- WNF-2.2 logika metryk nie powielana w kontrolerach;
- WNF-2.3 czytelne nazwy;
- WNF-2.4 złożone reguły obliczeń opisane (u nas: dokumentacja, bo w kodzie zakaz komentarzy wg `AGENTS.md`);
- WNF-2.5 bez nadmiernej komplikacji, wzorce tylko gdy pomagają;
- WNF-2.6 błędy obsługiwane przewidywalnie, bez ukrywania wyjątków i fałszywego sukcesu.

### WNF-3. Testy i pokrycie

- WNF-3.1 pokrycie **≥ 75% instruction coverage** kodu produkcyjnego, mierzone JaCoCo zintegrowanym w projekcie;
- WNF-3.2 testy logiki obliczeń, przypadków brzegowych, walidacji i endpointów;
- WNF-3.3 „wymagane są zarówno testy jednostkowe w zakresie adekwatnym do rozwiązania” — zdanie w źródle urwane; przyjmujemy testy jednostkowe i integracyjne (MockMvc);
- WNF-3.4 próg nie osiągany testami getterów/setterów;
- WNF-3.5 wykluczenia z raportu (klasy generowane, konfiguracja) jawnie opisane;
- WNF-3.6 wszystkie testy przechodzą.

### WNF-4. Stabilność i spójność danych

- WNF-4.1 obliczenia deterministyczne;
- WNF-4.2 brak estymacji, pusty sprint, brak wyników → wg udokumentowanych reguł;
- WNF-4.3 raporty nie łączą przypadkowo zadań z różnych sprintów lub projektów;
- WNF-4.4 zmiana schematu opisana i odtwarzalna przez prowadzącego.

### WNF-5. Wydajność

- WNF-5.1 bez zapytań per zadanie (N+1);
- WNF-5.2 bez ciężkich obliczeń i zbędnych wywołań sieciowych w kontrolerach;
- WNF-5.3 raporty dla danych demo bez zauważalnego oczekiwania;
- WNF-5.4 istotne ograniczenia wydajności opisane.

### WNF-6. Użyteczność API

- WNF-6.1 właściwe metody HTTP i kody statusu;
- WNF-6.2 czytelne błędy bez stack trace i szczegółów wewnętrznych;
- WNF-6.3 spójna struktura JSON;
- WNF-6.4 jednoznaczny, udokumentowany format dat i znaczników czasu;
- WNF-6.5 filtrowanie, sortowanie i reguły obliczeń opisane w dokumentacji.

### WNF-7. Odtwarzalność

- WNF-7.1 aktualna instrukcja uruchomienia aplikacji i testów;
- WNF-7.2 brak zależności od prywatnego środowiska;
- WNF-7.3 zero sekretów w repo;
- WNF-7.4 prowadzący uruchamia projekt standardowymi narzędziami wg dokumentacji.

## Organizacja pracy w GitHub

- GH-1 analiza codebase, plan, zadania w GitHub Issues/Project przypisane do osób, z kolejnością i zależnościami, powiązane z ID wymagań;
- GH-2 zadania małe i weryfikowalne; zmiany planu odzwierciedlone w GitHub;
- GH-3 wszystkie zmiany na jednym wspólnym branchu feature (u nas `feature/I1S-7.7-g2`);
- GH-4 każdy student pracuje na własnych branchach i scala je do brancha feature;
- GH-5 **każdy student ma ≥ 1 własny commit** przypisany do swojego konta GitHub (poprawny `user.name`/`user.email`);
- GH-6 logiczne commity z czytelnymi komunikatami;
- GH-7 brak commitów za innych członków zespołu.

## Oddanie

- ODD-1 końcowy PR z brancha feature do gałęzi wskazanej przez prowadzącego, z kompletem zmian;
- ODD-2 opis PR: podsumowanie, sposób testowania, wynik pokrycia, linki do Issues;
- ODD-3 PR aktualny, testy zielone;
- ODD-4 eksport repo z historią: `git bundle create scrum-analytics.bundle --all`, sprawdzony (niepusty);
- ODD-5 bundle na Moodle + link do repo i PR + skład zespołu.

## Dokumentacja (sekcja 9 źródła)

Do opisania w PR lub dokumentacji:

- DOC-1 zmodyfikowane elementy istniejącego kodu i powód;
- DOC-2 nowe klasy, endpointy, modele, migracje;
- DOC-3 jak liczone są velocity, burndown, burnup;
- DOC-4 zadania bez estymacji, zmiany zakresu sprintu, brak historii danych;
- DOC-5 uruchomienie aplikacji i testów;
- DOC-6 generowanie raportu pokrycia i uzyskany wynik;
- DOC-7 które GitHub Issues zostały zrealizowane.

## Macierz pokrycia

Stan na 2026-12-09 (oddanie, #249). Kolumna „Task” = issue w `ZPwJ/agile-project`.

| ID | Task | PR | Status | Uwagi |
|---|---|---|---|---|
| WF-1 | #229, #230, #231, #235, #338 | #232, #233, #234, #313, #340 | ✅ | `GET /api/sprints/{id}/report` (WF-1.1–1.8, `initialIssues`, 404); zakończony sprint liczony z event logu (#313); zadanie wchodzące do sprintu jako DONE liczone jako ukończone (#340) |
| WF-2 | #230, #231, #248 | #233, #234, #367 | ✅ | obliczenie przetestowane (WF-2.A5); status końcowy `DONE` (WF-2.A4) i źródło estymacji: aktualne dla aktywnego sprintu, z event logu dla zakończonego (WF-2.A6) opisane w README (#367) |
| WF-3 | #225, #239 | #237, #257 | ✅ | `GET /api/sprints/{id}/burndown`; reguły, zmiany zakresu i brak historii (`historyAvailable: false`) opisane w README |
| WF-4 | #225, #239 | #237, #257 | ✅ | `GET /api/sprints/{id}/burnup`; zmiany zakresu z event logu, opisane w README |
| WF-5 | #241, #336 | #256, #339 | ✅ | `GET /api/projects/{id}/sprints/summary`; stabilne sortowanie; zakończone sprinty z event logu jedną kwerendą (#339) |
| WF-6 | #242 | #342 | ✅ | `from`/`to` w zestawieniu, reguła nachodzenia na przedział, `from` > `to` → 400 |
| WF-7 | #243, #244 | #254, #344 | ✅ | `CsvWriter` z escapowaniem i ochroną przed formula injection (#254); `GET /api/projects/{id}/sprints/summary.csv` z filtrami `from`/`to`, `text/csv` i nazwą pliku (#344) |
| WNF-1 | #218, #223, #225 | #224, #226, #237 | ✅ | Flyway V1–V3; każda kolejna zmiana modelu = nowa migracja |
| WNF-2 | #229, #230 | #232, #233 | ✅ | warstwy controller → service → repository, wspólny `SprintMetricsService`, reguły opisane w README, błędy w `ApiExceptionHandler`; pilnowane w review (`code-review`) |
| WNF-3 | #246 | #360 | ✅ | reguła `jacoco:check` 75% instruction podpięta pod `verify`; wykluczone `AgileServerApplication`, `config` i `security`; kod Lomboka wykluczony przez `lombok.config` (`@Generated`); wynik w opisie końcowego PR |
| WNF-4 | #222, #223, #235, #247, #338 | #226, #313, #340, #363, #371 | ✅ | obliczenia z event logu i wstrzykiwanego `Clock`; pusty sprint i brak estymacji wg reguł z README (WNF-4.2, dane demo #363); zadanie spoza sprintu nie jest z niego usuwane (#371); migracje odtwarzalne (WNF-4.4) |
| WNF-5 | #241, #247, #336 | #256, #339, #363 | ✅ | zbiorcza kwerenda bez N+1 (#339); dane demo z profilem `demo` (#363) |
| WNF-6 | #229, #236, #248, #341, #370 | #232, #337, #367, #376, #377 | 🟡 | członkostwo w projekcie sprawdzane na endpointach sprintów i zestawienia (#337) oraz zadań, komentarzy i szczegółów projektu (#377); `409 Conflict` z `ProblemDetail` (#376); format dat i jednostki w README (#367). Znane ograniczenie: burndown/burnup, `PUT`/`DELETE /api/scrum-project` (tylko rola `sm`) i reguły DoD nie sprawdzają członkostwa |
| WNF-7 | #245, #247, #248 | #251, #363, #367 | ✅ | README: uruchomienie w Dockerze, z danymi demo, testy (JDK 21, Maven Wrapper), dokumentacja API analityki |
| GH-1, GH-2 | #245 | #251 | ✅ | tablica Project 13, zadania z ID wymagań i przypisaniem |
| GH-3, GH-4 | — | — | ✅ | wszystkie zmiany przez PR do `feature/I1S-7.7-g2` z własnych branchy; pilnowane przez hooki i branch protection |
| GH-5 | #249 | — | ✅ | na bazie: piotr, czarek, kacper (#256), bartek (#254, konta `Lares121` i `Bartusiom`), michal (#257) |
| GH-6, GH-7 | — | — | ✅ | jeden PR = jedno zadanie, commity autorów zadań |
| ODD-1…ODD-5 | #249 | — | 🟡 | końcowy PR, bundle, Moodle |
| DOC-1…DOC-7 | #248, #249 | #367 | ✅ | README: zmiany istniejącego kodu i nowe elementy (DOC-1, DOC-2), reguły obliczeń, brak estymacji, zmiany zakresu i brak historii (DOC-3, DOC-4), uruchomienie i testy (DOC-5), pokrycie i wykluczenia (DOC-6); lista zrealizowanych issue w opisie końcowego PR (DOC-7) |

Issue nie zamykają się automatycznie (`Closes #x` działa tylko przy merge do domyślnego brancha), więc po merge do `feature/I1S-7.7-g2` task zamykamy i ustawiamy `Done` ręcznie.

## Definition of Done

- [x] WF-1 raport sprintu
- [x] WF-2 velocity
- [x] WF-3 burndown
- [x] WF-4 burnup
- [x] WF-5 porównanie sprintów
- [x] WF-6 filtrowanie
- [x] WF-7 eksport CSV
- [x] dokumentacja API i instrukcja uruchomienia aktualne
- [x] wszystkie testy przechodzą
- [x] pokrycie ≥ 75% (instruction, JaCoCo)
- [x] zadania i podział pracy w GitHub
- [x] każdy student ma ≥ 1 własny commit
- [x] wszystkie zmiany na jednym branchu feature
- [ ] końcowy PR z brancha feature
- [ ] bundle z historią na Moodle
