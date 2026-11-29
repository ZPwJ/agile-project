# Obsługa błędów API

Zadanie 03 (#99). Wymagania: WNF-2, WNF-6.

## Format odpowiedzi

Każdy błąd obsłużony przez aplikację ma treść JSON (`Content-Type: application/json`) o tych samych polach co domyślny błąd Spring Boot:

```json
{
  "timestamp": "2026-11-29T16:57:26.018Z",
  "status": 404,
  "error": "Not Found",
  "message": "Issue with given ID does not exists",
  "path": "/api/issue/details/999999"
}
```

| Pole | Znaczenie |
|---|---|
| `timestamp` | chwila wystąpienia błędu, ISO-8601 UTC |
| `status` | kod HTTP |
| `error` | nazwa kodu HTTP, np. `Not Found` |
| `message` | czytelny komunikat, bez szczegółów wewnętrznych |
| `path` | ścieżka żądania |

Odpowiedź nigdy nie zawiera stosu wywołań, nazwy klasy wyjątku ani treści zapytań SQL. Błąd JSON jest zwracany także wtedy, gdy klient akceptuje tylko inny typ, np. `Accept: text/csv` przy eksporcie CSV.

Odpowiedzi 401 (brak lub niepoprawny token) wysyła Spring Security przed wywołaniem kontrolera, z nagłówkiem `WWW-Authenticate` i bez treści.

## Mapowanie wyjątków

Mapowanie realizuje `GlobalExceptionHandler` (`io.github.student.agile.exception.handler`).

| Wyjątek | Kod | Komunikat |
|---|---|---|
| `ResourceNotFoundException` | 404 | z wyjątku |
| `InvalidRequestException`, `NullIdentifierException` | 400 | z wyjątku |
| `ForbiddenOperationException` | 403 | z wyjątku |
| `BusinessRuleViolationException` | 409 | z wyjątku |
| `ResponseStatusException` (moduł analityczny) | z wyjątku | `reason` z wyjątku |
| `MethodArgumentTypeMismatchException`, np. `/api/issue/details/abc` | 400 | `Invalid value 'abc' for parameter 'id'` |
| `HttpMessageNotReadableException` (niepoprawny JSON) | 400 | `Malformed request body` |
| `MissingServletRequestParameterException` | 400 | opis brakującego parametru |
| `HttpRequestMethodNotSupportedException` | 405 | opis Spring |
| `HttpMediaTypeNotSupportedException` | 415 | opis Spring |
| `HttpMediaTypeNotAcceptableException` | 406 | bez treści |
| `AccessDeniedException` (`@PreAuthorize`, np. brak roli `sm`) | 403 | `Access denied` |
| każdy inny wyjątek | 500 | `Internal server error`; szczegóły i stos wywołań trafiają tylko do logu serwera |

Wyjątki domenowe znajdują się w `io.github.student.agile.exception.definition`, a komunikaty w `ExceptionMessages`.

## Które błędy dają który kod

- **404:** nieistniejący projekt, sprint, zadanie, komentarz, reguła DoD, status zadania.
- **400:**
  - pusty identyfikator, brak `projectID`, pusta nazwa lub opis zadania;
  - nieistniejący typ lub priorytet podany w treści żądania;
  - ujemna estymacja przy tworzeniu i edycji zadania (brak estymacji i 0 są dozwolone);
  - niepoprawne daty filtra zestawienia.
- **403:** edycja lub usunięcie cudzego komentarza, operacja na projekcie bez uprawnień, raport dla użytkownika spoza projektu.
- **409:** naruszenie reguł stanu:
  - nazwa sprintu lub projektu nie jest unikalna;
  - przekroczono liczbę użytkowników;
  - uruchomienie zakończonego, pustego lub już aktywnego sprintu albo sprintu z datą startu w przyszłości;
  - dodanie zadania do zakończonego sprintu albo zadania z innego projektu, ukończonego lub przypisanego do innego sprintu;
  - zmiana statusu poza aktywnym sprintem lub z naruszeniem kolejności;
  - raport sprintu, który się nie rozpoczął.
- **500:** brak danych słownikowych w bazie (np. statusu `TO_DO`) i inne błędy wewnętrzne.

## Testy

- `GlobalExceptionHandlerTest`: mapowanie każdego typu wyjątku na kod i treść, brak szczegółów przy 500, JSON przy `Accept: text/csv`.
- `ApiErrorResponseIntegrationTest` (MockMvc): kody 400, 403, 404, 405 i 409 istniejących endpointów, w tym ujemna estymacja i rola wymagana przez `@PreAuthorize`.
