# 05 – Brakujące testy

Status: ready-for-human
Assignee: Dominik Długołencki
Blocked by: 01 (część o Issue i analityce: 03, 04)

## Problem

Brak testów dla `CommitmentRuleService`, `UserService`, mapperów i większości kontrolerów (są tylko Project i SprintAnalytics).

## Do zrobienia (w kolejności ważności)

1. Mockito: `CommitmentRuleServiceImpl`, `UserServiceImpl`.
2. Po 03 i 04: przepisać `SprintAnalyticsServiceTest` na Mockito (zostawione z 02).
3. Mappery: proste testy jednostkowe.
4. Jeśli zostanie czas: `@WebMvcTest` dla `IssueRestController`, `SprintRestController`, `CommentRestController`, `CommitmentRuleRestController`, `IssueDictionaryRestController` (status HTTP + walidacja wejścia).

## Kryteria akceptacji

- [ ] Każdy serwis ma test jednostkowy.
- [ ] `mvn verify` na końcowym `feature/i1s-7_2-g3` przechodzi, pokrycie ≥ 75%.
