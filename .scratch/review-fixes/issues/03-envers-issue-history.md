# 03 – Historia issue przez Hibernate Envers zamiast ręcznej `IssueHistory`

Status: ready-for-human
Assignee: ksiek-14
Blocked by: 01

## Problem

Historię prowadzimy ręcznie: encja `IssueHistory`, `IssueHistoryRepository`, `IssueHistoryService`, wywołania `recordSnapshot` w `IssueServiceImpl` (create/update/zmiana statusu, w tym explicit snapshot przy usuwaniu issue ze sprintu) i `SprintServiceImpl` (dodanie/usunięcie ze sprintu, zamknięcie sprintu z `closedAt`). Analityka (`SprintAnalyticsServiceImpl`: `findAllForIssuesEverInSprint`, `stateAt`, `inSprintAt`, `remainingAt`) odtwarza z tych snapshotów stan na dany moment.

## Do zrobienia

- Dodać zależność `org.hibernate.orm:hibernate-envers`.
- `@Audited` na `Issue`. Relacje do nieaudytowanych encji: `@Audited(targetAuditMode = NOT_AUDITED)`. Audytować tylko to, czego potrzebuje analityka: sprint, status, estymacja.
- Migracja **V5**: tabele `revinfo` i `issue_aud`, `drop table issue_history`. Starych danych nie przenosimy.
- Usuwanie issue: `org.hibernate.envers.store_data_at_delete=true`, żeby rewizja DEL miała sprint i estymację (zastępuje `recordExplicitSnapshot`).
- Zamknięcie sprintu: raport porównuje rewizje z `Sprint.closedAt`. Sprawdzić, czy wystarczy, że zapisy w jednej transakcji dostają jedną rewizję. Jeśli tak, `MonotonicClock` do usunięcia.
- Usunąć `IssueHistory`, repozytorium, serwis, ich wywołania i `IssueHistoryServiceTest`.
- Przepisać odczyt w analityce na `AuditReaderFactory.get(em).createQuery().forRevisionsOfEntity(Issue.class, false, true)` z filtrem po issue, które były kiedykolwiek w sprincie.
- Dodać ustawienia Enversa do `application.yml` (main i test).
- Zaktualizować README: miejsca o `issue_history` i granicy „data from before V3”.

## Kryteria akceptacji

- [ ] Brak ręcznego zapisu historii w kodzie.
- [ ] Istniejące testy raportu, burndown i burnup przechodzą **bez zmiany asercji**.
- [ ] Test `@DataJpaTest` albo integracyjny: zmiana statusu lub sprintu tworzy rewizję.
- [ ] `mvn verify` przechodzi, pokrycie ≥ 75%.
- [ ] **Sprawdzian o połowie dnia:** zgłosić zespołowi, czy odczyt w analityce działa.
