# 04 – Estymacja jako value object z jednostką

Status: ready-for-human
Assignee: davidoss02
Blocked by: 01 (zmiany w `Issue` i analityce po merge'u 03)

## Problem

`Integer estimation` w `Issue`, `IssueHistory`, `IssueDTO`, `IssueMRO`, `IssueDTOMapper`, `IssueServiceImpl`, a sumowanie w `SprintAnalyticsServiceImpl` (`sumEstimation`, `remainingEstimation` w raporcie, porównaniu i CSV) operuje na gołych intach.

## Do zrobienia

- `@Embeddable record Estimation(int value, EstimationUnit unit)` z walidacją (wartość ≥ 0, jednostka wymagana) i `plus()`, które odrzuca różne jednostki.
- `enum EstimationUnit { STORY_POINTS, HOURS }`. Celowo mało jednostek, wiele nie było oczekiwane.
- Migracja **V6**: kolumna `estimation_unit` (istniejące wiersze: `STORY_POINTS`), także w `issue_aud`.
- DTO, MRO, mapper: estymacja jako obiekt (`value` + `unit`). Zaktualizować `client/http` i README, jeśli opisują payload.
- Analityka sumuje `Estimation`. W odpowiedziach raportu, porównania i CSV podać jednostkę.
- Poprawić `IssueBuilder` (testy), `src/test/resources/data.sql`, dane demo i przykłady JSON w README.
- Zdecydować o kolumnie jednostki w CSV porównania.

## Kolejność, żeby nie kolidować z 03

1. Od razu: `Estimation`, `EstimationUnit`, jej testy jednostkowe, DTO, MRO, mapper.
2. Po merge'u 03: rebase, zmiana w `Issue`, migracja V6, analityka.

## Kryteria akceptacji

- [ ] Nigdzie w domenie ani DTO nie ma `Integer estimation`.
- [ ] Testy jednostkowe `Estimation` (sumowanie, różne jednostki, wartości ujemne, null).
- [ ] Testy analityki przechodzą. Asercje zmienione tylko o jednostkę.
- [ ] `mvn verify` przechodzi, pokrycie ≥ 75%.
