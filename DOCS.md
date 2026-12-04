# dokumentacja zmian do Pull Requesta

## Zmiany w istniejących funkcjonalnościach
- Do encji sprintu dodane nowe pole z datą zakończenia. Można je edytować tymi samymi endpointami, co datę rozpoczęcia oraz jest automatycznie ustawiane przy kończeniu sprintu, jeśli było puste. Nie może być większa od daty rozpoczęcia.
- Endpointy GET w sprint-rest-controller zwracają datę zakończenia sprintu.
- PATCH /api/sprint/project/{id}/stop nie usuwa sprintu, tylko ustawia go jako zakończony. Jednoczeńsie usuwa z niego nieukończone zadania (dowolny status oprócz DONE), ukończone zadania pozostają w sprincie.
- Nie można rozpocząć ukończonego sprintu ani sprintu z datą zakończenia w przeszłości.
- Do encji zadania dodano datę ukończenia, nie można edytować jej ręcznie, jest ustawiana przy zmianie statusu na DONE.
- Dodana nowa encja SprintBacklogHistory przechowująca historię przyporządkowania zadań do sprintów.
- Dodany pomocnik SprintHistoryService dodający/usuwający zadania do sprintów z zapisem historii.
- Usunięcie zadania ze sprintu pozostawia ślad w historii, całkowite usunięcie zadania lub sprintu usuwa jego historię.
- Naprawiono błąd, w wyniku którego skrypt SQL wypełniający tabele słownikowe nie uruchamiał się.

## Nowe funkcjonalności

## Migracja bazy danych do nowej wersji
Po uruchomieniu nowej wersi aplikacja spróbuje uzupełnić brakujące dane historyczne:
- Dla każdego zadania z przypisanym sprintem powstanie wiersz w tabeli Sprint_History_Service z datą rozpoczęcia równą LAST_MODIFIED_DATE zadania.
- Dla każdego ukończonego zadania data ukończenia zostanie uzupełniona LAST_MODIFIED_DATE zadania.
Statystyki będą generowane poprawnie od momentu przejścia na nową wersję.

# uwagi do grupy
- Zaleca się dodawanie/usuwanie zadań ze sprintów za pomocą SprintHistoryService, a nie bezpośrednio przez repozytorium, żeby nie zapomnieć o zapisie do historii.
- PostgreSql przechowuje czas z mniejszą dokładnościa, niż Java. W związku z tym wyszukiwanie w bazie danych dat z jakiegoś przedziału może nie zwrócić wiersza z datą równą końcowi przedziału. Z tego powodu przy pobieraniu historii z SprintHistoryRepository zaleca się zaokrąglanie dat do mikrosekund lub pobieranie z SprintHistoryService.

