# Obsługa błędów API

Wszystkie błędy zwracane przez API mają tę samą strukturę JSON (`ApiError`):

```json
{
  "timestamp": "2026-12-09T10:15:30.123Z",
  "status": 404,
  "error": "Not Found",
  "code": "RESOURCE_NOT_FOUND",
  "message": "Sprint with given ID does not exists",
  "path": "/api/sprint/active/42",
  "details": [ { "field": "name", "message": "must not be blank" } ]
}
```

`details` pojawia się tylko przy błędach walidacji. Odpowiedź nigdy nie zawiera stack trace'a,
nazw klas wyjątków ani szczegółów wewnętrznych (te trafiają wyłącznie do logu serwera).

| Wyjątek | HTTP | `code` |
|---|---|---|
| `ResourceNotFoundException` | 404 | `RESOURCE_NOT_FOUND` |
| `InvalidDateRangeException` | 400 | `INVALID_DATE_RANGE` |
| `InvalidRequestException`, `NullIdentifierException` | 400 | `INVALID_REQUEST` |
| `MethodArgumentNotValidException`, `ConstraintViolationException` | 400 | `VALIDATION_ERROR` |
| błędny JSON / zły typ parametru / brak parametru | 400 | `INVALID_REQUEST` |
| `ForbiddenOperationException`, `AccessDeniedException` | 403 | `FORBIDDEN` |
| `ConflictException` | 409 | `CONFLICT` |
| `BusinessRuleViolationException` | 422 | `BUSINESS_RULE_VIOLATION` |
| `HttpRequestMethodNotSupportedException` | 405 | `METHOD_NOT_ALLOWED` |
| pozostałe | 500 | `INTERNAL_ERROR` (komunikat: `Unexpected error occurred`) |

Obsługa: `exception/handler/GlobalExceptionHandler`. Testy: `GlobalExceptionHandlerTest`.

## Moduł analytics

Endpointy analityki mają własny `AnalyticsExceptionHandler` (`Ordered.HIGHEST_PRECEDENCE`) i format `ApiErrorDTO`
z kodami z `docs/analytics.md`, sekcja 4.5. `GlobalExceptionHandler` ma `Ordered.LOWEST_PRECEDENCE`,
więc obsługuje tylko to, czego nie obsłużył handler modułu.
Test: `AnalyticsErrorHandlingIntegrationTest`.
