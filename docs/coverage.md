# Pokrycie kodu testami (JaCoCo)

Zadanie 16 (#112). Wymaganie: WNF-3.

## Próg

`mvn verify` kończy się niepowodzeniem (`BUILD FAILURE`, komunikat `Coverage checks have not been met`), gdy pokrycie instrukcji kodu produkcyjnego spadnie poniżej **75%**. Regułę definiuje wykonanie `check` wtyczki `jacoco-maven-plugin` w `pom.xml`:

| Element | Licznik | Wartość | Minimum |
|---|---|---|---|
| `BUNDLE` (cały moduł) | `INSTRUCTION` | `COVEREDRATIO` | `0.75` |

## Zakres pomiaru

- Mierzone są wszystkie klasy z `src/main/java`, bez wyłączeń (`excludes`) w konfiguracji JaCoCo. Klasy konfiguracyjne, DTO, encje i kontrolery wliczają się do wyniku.
- Pomijane są tylko metody wygenerowane przez Lombok (gettery, settery, buildery, `equals`, `hashCode`, `toString`). Lombok oznacza je adnotacją `@lombok.Generated`, a JaCoCo pomija tak oznaczony kod. `lombok.config` włącza to jawnie (`lombok.addLombokGeneratedAnnotation = true`). Lombok 1.18.42 robi to także domyślnie, więc plik nie zmienia obecnego wyniku, tylko utrwala zakres na wypadek zmiany wersji.
- Kod testów (`src/test`) nie jest mierzony.

## Uruchomienie lokalne

Z Javą 21 i Mavenem:

```bash
mvn verify
```

Bez lokalnej Javy, w kontenerze:

```bash
mkdir -p ~/.m2
docker run --rm -u "$(id -u):$(id -g)" \
  -v "$PWD":/app -w /app \
  -v "$HOME/.m2":/var/maven/.m2 -e MAVEN_CONFIG=/var/maven/.m2 \
  maven:3.9.9-eclipse-temurin-21 mvn -B -Duser.home=/var/maven verify
```

Raport powstaje w fazie `prepare-package`, więc tworzą go zarówno `mvn package`, jak i `mvn verify`:

- HTML: `target/site/jacoco/index.html`
- XML i CSV: `target/site/jacoco/jacoco.xml`, `target/site/jacoco/jacoco.csv`

Samo `mvn test` raportu nie generuje (można dodać `jacoco:report`: `mvn test jacoco:report`).

## CI

Workflow `.github/workflows/maven.yml` uruchamia `mvn -B verify` dla `push` i `pull_request` na gałęziach `main` i `feature/i1s-7_7-g3`, a także ręcznie (`workflow_dispatch`). Po każdym przebiegu, także nieudanym:

- podsumowanie przebiegu (zakładka **Summary**) zawiera tabelę z pokryciem instrukcji i progiem;
- raport JaCoCo jest do pobrania jako artefakt `jacoco-report`.

## Wyniki

### Stan końcowy

Pomiar na `feature/i1s-7_7-g3` (commit `fdf0f07`, po zadaniach 03 i 14), 281 testów, `mvn verify`: `BUILD SUCCESS`, `All coverage checks have been met`.

| Pokryte instrukcje | Wszystkie instrukcje | Pokrycie | Próg |
|---|---|---|---|
| 4440 | 5209 | 85,24% | 75% |

| Pakiet (`io.github.student.agile`) | Pokrycie |
|---|---|
| `resource.service` | 85,7% (3089 / 3603) |
| `resource.controller` | 49,1% (142 / 289), w tym `SprintReportRestController` 100% (59 / 59) |
| `resource.mapper` | 94,0% (220 / 234) |
| `resource.dto` | 100% (246 / 246) |
| `resource.domain`, `resource.domain.dictionary` | 100% (244 / 244) |
| `exception.handler` | 77,4% (161 / 208) |
| `exception.definition` | 100% (20 / 20) |
| `security` | 98,2% (216 / 220) |
| `config` | 65,3% (66 / 101) |
| `utils`, `utils.collection` | 100% (36 / 36) |
| klasa startowa `AgileServerApplication` | 0% (0 / 8) |

Spadek z 86,02% wynika z nowego kodu z zadań 03 (globalna obsługa błędów) i 14 (konfiguracja bazy demonstracyjnej), który nie jest w całości pokryty.

### Pomiar przy wprowadzeniu progu (zadanie 16)

Pomiar na `feature/i1s-7_7-g3` (commit `6d3262a`), 262 testy:

| Pomiar | Pokryte instrukcje | Wszystkie instrukcje | Pokrycie |
|---|---|---|---|
| Przed zmianami | 4178 | 4857 | 86,02% |
| Po zmianach (`lombok.config`, próg) | 4178 | 4857 | 86,02% |

Wynik się nie zmienia, bo zadanie nie dodaje kodu produkcyjnego, a kod Lomboka był pomijany już wcześniej (patrz zakres pomiaru). PR #178 podawał 79,25%; od tamtej pory doszły kolejne testy.

Pokrycie instrukcji według pakietów (`io.github.student.agile`):

| Pakiet | Pokrycie |
|---|---|
| `resource.service` | 86,3% (3074 / 3561) |
| `resource.controller` | 49,1% (142 / 289) |
| `resource.mapper` | 94,0% (220 / 234) |
| `resource.dto` | 100% (246 / 246) |
| `resource.domain`, `resource.domain.dictionary` | 100% (244 / 244) |
| `security` | 98,2% (216 / 220) |
| `utils`, `utils.collection` | 100% (36 / 36) |
| `config` | 0% (0 / 15) |
| `exception.definition` | 0% (0 / 4) |
| klasa startowa `AgileServerApplication` | 0% (0 / 8) |

Najsłabiej pokryte są kontrolery spoza modułu analitycznego. `CommitmentRuleRestController`, `CommentRestController` i `IssueDictionaryRestController` mają 0%, a `IssueRestController` 29% (20 / 70): ich logika jest testowana na poziomie serwisów, bez żądań HTTP. `SprintReportRestController` ma 100%.
