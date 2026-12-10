--czyszczenie starej bazy
delete from SPRINT_BACKLOG_HISTORY;
delete from BACKLOG_ISSUES;
delete from ISSUE_COMMENTS;
delete from ISSUE;
delete from ISSUE_PRIORITY;
delete from ISSUE_TYPE;
delete from ISSUE_STATUS;
delete from COMMENTS;
delete from SPRINT;
delete from PROJECT_DOD;
delete from USERS;
delete from PROJECT;
delete from BACKLOG;
delete from COMMITMENT_RULE;

--slowniki
INSERT INTO ISSUE_STATUS(STATUSID, STATUS_NAME) VALUES (1, 'TO_DO') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_STATUS(STATUSID, STATUS_NAME) VALUES (2, 'IN_PROGRESS') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_STATUS(STATUSID, STATUS_NAME) VALUES (3, 'CODE_REVIEW') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_STATUS(STATUSID, STATUS_NAME) VALUES (4, 'IN_TESTS') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_STATUS(STATUSID, STATUS_NAME) VALUES (5, 'DONE') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_TYPE(ISSUE_TYPEID, TYPE) VALUES (1, 'USER_STORY') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_TYPE(ISSUE_TYPEID, TYPE) VALUES (2, 'BUG') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_TYPE(ISSUE_TYPEID, TYPE) VALUES (3, 'TO_DO') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_TYPE(ISSUE_TYPEID, TYPE) VALUES (4, 'AOA') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_PRIORITY(ISSUE_PRIORITYID, PRIORITY) VALUES (1, 'CRITICAL') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_PRIORITY(ISSUE_PRIORITYID, PRIORITY) VALUES (2, 'HIGH') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_PRIORITY(ISSUE_PRIORITYID, PRIORITY) VALUES (3, 'MEDIUM') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_PRIORITY(ISSUE_PRIORITYID, PRIORITY) VALUES (4, 'LOW') ON CONFLICT DO NOTHING;
INSERT INTO ISSUE_PRIORITY(ISSUE_PRIORITYID, PRIORITY) VALUES (5, 'TRIVIAL') ON CONFLICT DO NOTHING;

--dane demowe
INSERT INTO BACKLOG (BACKLOGID,CREATED_BY,LAST_MODIFIED_BY,CREATED_DATE,LAST_MODIFIED_DATE) VALUES
(1,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(2,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);
INSERT INTO PROJECT (PROJECTID,NAME,DESCRIPTION,PROJECT_GOAL,BACKLOGID,PROJECT_OWNER,CREATED_BY,LAST_MODIFIED_BY,CREATED_DATE,LAST_MODIFIED_DATE) VALUES
(1,'Projekt A','Sklep internetowy','Spelnienie oczekiwan klientow co do jakosci na podstawie ankiety',1,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(2,'Projekt B','API do zarzadzania scrumem','Stworzenie aplikacji',2,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);
INSERT INTO USERS (PROJECT_ID,USERIDS) VALUES (1,'admin@agile.local'),(2,'admin@agile.local');
INSERT INTO SPRINT (SPRINTID,PROJECTID,NAME,SPRINT_GOAL,ACTIVE,IS_DONE,START_DATE,END_DATE,CREATED_BY,LAST_MODIFIED_BY,CREATED_DATE,LAST_MODIFIED_DATE) VALUES
(1,1,'Listopad, tydzien 4','','false','true','2026-11-23 08:15','2026-11-27 16:00','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(2,1,'Grudzien, tydzien 1','','false','true','2026-11-30 08:15','2026-12-04 16:00','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(3,1,'Grudzien, tydzien 2','','true','false','2026-12-07 08:15','2026-12-11 16:00','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(4,1,'Grudzien, tydzien 3','','false','false','2026-12-14 08:15','2026-12-18 16:00','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(5,2,'Sprint 1','','false','true','2026-11-03 08:19','2026-11-13 15:59','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(6,2,'Sprint 2','','false','true','2026-11-16 08:21','2026-12-01 08:02','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(7,2,'Sprint 3','','true','false','2026-12-23 08:15',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(8,2,'Sprint 4','','false','false',null,null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);
INSERT INTO ISSUE (ISSUEID,PROJECTID,NAME,DESCRIPTION,ESTIMATION,ISSUE_TYPEID,ISSUE_PRIORITYID,ISSUE_STATUSID,DONE_DATE,SPRINTID,REPORTERID,CREATED_BY,LAST_MODIFIED_BY,CREATED_DATE,LAST_MODIFIED_DATE) VALUES
(1,1,'Dodac sortowanie po cenie','Opis issue 1',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-23 15:55',1,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(2,1,'Naprawic znikajace produkty','Opis issue 2',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-25 12:34',1,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(3,1,'Dodac tryb ciemny','Opis issue 3',null,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-26 14:00',1,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(4,1,'Dodac wersje mobilna','Opis issue 4',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-27 14:00',1,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(5,1,'Poprawic szybkosc wyszukiwania','Opis issue 5',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-30 08:45',2,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(6,1,'Powiekszyc limit znakow opisu produktu','Opis issue 6',2,floor(random()*3)+1,floor(random()*4)+1,5,'2026-12-01 15:23',2,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(7,1,'Dodac filtorwanie po kolorze','Opis issue 7',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-12-02 13:13',2,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(8,1,'W nazwie produktu tekst ma byc obcinany, nie zawijany','Opis issue 8',2,floor(random()*3)+1,floor(random()*4)+1,5,'2026-12-04 15:30',2,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(9,1,'Dodac limit rozmiaru obrazu','Opis issue 9',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-12-08 08:40',3,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(10,1,'Rozwijane menu na stronie produktu nie dziala w starych przegladarkach','Opis issue 10',2,floor(random()*3)+1,floor(random()*4)+1,5,'2026-12-10 10:12',3,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(11,1,'Tabela rozmiarow ubran sie rozjezdza','Opis issue 11',1,floor(random()*3)+1,floor(random()*4)+1,4,null,3,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(12,1,'Dodac 2FA','Opis issue 12',1,floor(random()*3)+1,floor(random()*4)+1,2,null,3,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(13,1,'Blad w filtowaniu po kolorze','Opis issue 13',1,floor(random()*3)+1,floor(random()*4)+1,1,null,3,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(14,2,'Dodanie przechowywania historii','Opis issue 14',2,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-05 09:10',5,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(15,2,'Dodanie testow przechowywania historii','Opis issue 15',null,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-07 08:55',5,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(16,2,'Dodanie raportu 1 sprintu','Opis issue 16',2,floor(random()*3)+1,floor(random()*4)+1,1,null,null,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(17,2,'Dodanie testow raportu 1 sprintu','Opis issue 17',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-09 15:10',5,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(18,2,'Dodanie obliczania velocity','Opis issue 18',2,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-09 13:20',5,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(19,2,'Dodanie testow obliczania velocity','Opis issue 19',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-12 15:55',5,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(20,2,'Dodanie burndown chart','Opis issue 20',1,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-17 14:55',6,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(21,2,'Dodanie testow burndown chart','Opis issue 21',4,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-23 11:11',6,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(22,2,'Dodanie burnup chart','Opis issue 22',3,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-29 15:00',6,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(23,2,'Dodanie testow burnup chart','Opis issue 23',4,floor(random()*3)+1,floor(random()*4)+1,5,'2026-11-30 16:00',6,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(24,2,'Dodanie porownywania sprintow','Opis issue 24',2,floor(random()*3)+1,floor(random()*4)+1,5,'2026-12-08 12:14',7,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(25,2,'Dodanie testow porownywania sprintow','Opis issue 25',3,floor(random()*3)+1,floor(random()*4)+1,3,'2026-11-05 09:10',7,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(26,2,'Dodanie filtrowania do zestawien sprintow','Opis issue 26',4,floor(random()*3)+1,floor(random()*4)+1,2,null,7,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(27,2,'Dodanie testow filtrowania zestawien sprintow','Opis issue 27',2,floor(random()*3)+1,floor(random()*4)+1,2,null,7,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(28,2,'Dodanie eksportu raportu do csv','Opis issue 28',1,floor(random()*3)+1,floor(random()*4)+1,1,null,7,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(29,2,'Dodanie testow eksportu raportu do csv','Opis issue 29',5,floor(random()*3)+1,floor(random()*4)+1,1,null,8,'admin@agile.local','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);

INSERT INTO SPRINT_BACKLOG_HISTORY (HISTORYID,SPRINTID,ISSUEID,START_DATE,END_DATE,CREATED_BY,LAST_MODIFIED_BY,CREATED_DATE,LAST_MODIFIED_DATE) VALUES
(1,1,1,'2026-11-23 08:07',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(2,1,2,'2026-11-23 08:07',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(3,1,3,'2026-11-23 08:08',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(4,1,4,'2026-11-23 08:08',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(5,1,5,'2026-11-23 08:08','2026-11-27 16:00','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(6,2,5,'2026-11-30 08:09',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(7,2,6,'2026-11-30 08:09',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(8,2,7,'2026-11-30 08:09',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(9,2,8,'2026-11-30 08:09',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(10,3,9,'2026-12-07 08:05',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(11,3,10,'2026-12-07 08:05',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(12,3,11,'2026-12-07 08:06',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(13,3,12,'2026-12-07 08:06',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(14,3,13,'2026-12-07 08:06',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(15,5,14,'2026-11-03 08:10',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(16,5,15,'2026-11-03 08:10',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(17,5,16,'2026-11-03 08:10','2026-11-07 13:13','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(18,5,17,'2026-11-03 08:10',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(19,5,18,'2026-11-03 08:10',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(20,5,19,'2026-11-10 08:15',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(21,5,20,'2026-11-10 08:15','2026-11-13 15:59','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(22,6,20,'2026-11-16 08:15',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(23,6,21,'2026-11-16 08:15',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(24,6,22,'2026-11-16 08:15',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(25,6,23,'2026-11-16 08:15',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(26,6,24,'2026-11-16 08:15','2026-11-16 08:17','admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(27,7,24,'2026-11-16 08:20',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(28,7,25,'2026-12-01 08:28',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(29,7,26,'2026-12-01 08:28',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(30,7,27,'2026-12-01 08:28',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(31,7,28,'2026-12-01 08:28',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP),
(32,8,29,'2026-12-01 08:28',null,'admin@agile.local','admin@agile.local',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);

SELECT setval('backlog_seq',3);
SELECT setval('project_seq',3);
SELECT setval('sprint_seq',9);
SELECT setval('issue_seq',30);
SELECT setval('sprintbackloghistory_seq',33);
COMMIT;
