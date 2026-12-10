# 01 – Pakiety po funkcjonalności i dostęp pakietowy

Status: ready-for-agent
Assignee: Dominik Długołencki (wykonuje Claude)
Blocked by: –

## Problem

Podział jest po warstwach (`resource/controller|domain|dto|mapper|repository|service`), a `exception`, `config` i `utils` leżą poziom wyżej. Przez to każda klasa musi być `public`.

## Do zrobienia

- Przenieść klasy do pakietów: `issue`, `sprint`, `analytics`, `project` (z `Backlog`), `comment`, `dictionary`, `commitment`, `user`, `security`, `common` (exception, utils, config).
- Usunąć `public` ze wszystkiego, czego nie używa inny pakiet: `*Impl`, repozytoria, mappery, kontrolery, klasy pomocnicze (`SprintTimeline`, `MonotonicClock`).
- Przenieść testy do pakietów odpowiadających kodowi.
- Bez zmian w logice.
- Zaktualizować wykluczenia JaCoCo w `pom.xml` (`config/**` po przeniesieniu do `common/config`) i sekcję o JaCoCo w README.
- Dopisać do README krótki opis struktury pakietów.

## Kryteria akceptacji

- [ ] Brak pakietu `resource`.
- [ ] `public` zostaje tylko na interfejsach serwisów i DTO używanych między pakietami (plus `AgileServerApplication`).
- [ ] `mvn verify` przechodzi, pokrycie ≥ 75%.
- [ ] Szybki merge, bo blokuje 02–05.
