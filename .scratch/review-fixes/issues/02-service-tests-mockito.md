# 02 – Testy serwisowe bez kontekstu Springa

Status: ready-for-human
Assignee: Dominik Długołencki
Blocked by: 01

## Problem

Wszystkie testy w `service/` (`CommentServiceTest`, `DictionaryServiceTest`, `IssueServiceTest`, `ProjectServiceTest`, `SprintServiceTest`, `SprintAnalyticsServiceTest`, `IssueHistoryServiceTest`) mają `@SpringBootTest` + `@MockBean`, czyli podnoszą cały kontekst, żeby przetestować jedną klasę.

## Do zrobienia

- Przepisać na `@ExtendWith(MockitoExtension.class)`, `@Mock` dla zależności, `@InjectMocks` dla `*Impl`.
- Test leży w tym samym pakiecie co klasa (wymagane przy dostępie pakietowym po 01).
- **Nie ruszać** `IssueHistoryServiceTest` ani `SprintAnalyticsServiceTest`, bo zmieniają je 03 i 04. Przepisać je na końcu, po merge'u 03 i 04.
- Testy integracyjne (`integration/`) zostają z kontekstem Springa.

## Kryteria akceptacji

- [ ] Żaden test jednostkowy serwisu nie ma `@SpringBootTest`.
- [ ] Asercje sprawdzają to samo co wcześniej.
- [ ] `mvn verify` przechodzi, pokrycie ≥ 75%.
