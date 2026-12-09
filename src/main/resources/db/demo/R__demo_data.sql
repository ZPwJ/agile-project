DROP TABLE IF EXISTS demo_obsolete_comment;
DROP TABLE IF EXISTS demo_obsolete_rule;

CREATE TABLE demo_obsolete_comment AS
SELECT comments_commentid AS commentid
FROM issue_comments
WHERE issue_issueid IN (SELECT issueid FROM issue WHERE projectid IN (900001, 900002) OR issueid >= 900000);

CREATE TABLE demo_obsolete_rule AS
SELECT dod_id AS ruleid
FROM project_dod
WHERE project_projectid IN (900001, 900002);

DELETE FROM issue_comments WHERE comments_commentid IN (SELECT commentid FROM demo_obsolete_comment);
DELETE FROM comments WHERE commentid IN (SELECT commentid FROM demo_obsolete_comment);
DELETE FROM project_dod WHERE dod_id IN (SELECT ruleid FROM demo_obsolete_rule);
DELETE FROM commitment_rule WHERE id IN (SELECT ruleid FROM demo_obsolete_rule);

DROP TABLE demo_obsolete_comment;
DROP TABLE demo_obsolete_rule;

DELETE FROM backlog_issues
WHERE backlog_backlogid IN (900001, 900002)
   OR issues_issueid IN (SELECT issueid FROM issue WHERE projectid IN (900001, 900002) OR issueid >= 900000);

DELETE FROM sprint_issue_event
WHERE id >= 900000
   OR sprint_id IN (SELECT sprintid FROM sprint WHERE projectid IN (900001, 900002) OR sprintid >= 900000);

DELETE FROM issue WHERE projectid IN (900001, 900002) OR issueid >= 900000;

UPDATE issue SET sprintid = NULL
WHERE sprintid IN (SELECT sprintid FROM sprint WHERE projectid IN (900001, 900002) OR sprintid >= 900000);

DELETE FROM sprint WHERE projectid IN (900001, 900002) OR sprintid >= 900000;
DELETE FROM users WHERE project_id IN (900001, 900002);
DELETE FROM project WHERE projectid IN (900001, 900002);
DELETE FROM backlog WHERE backlogid IN (900001, 900002);

INSERT INTO backlog (backlogid, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (900001, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP),
    (900002, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP);

INSERT INTO project (projectid, created_by, created_date, last_modified_by, last_modified_date,
                     description, name, project_goal, project_owner, backlogid) VALUES
    (900001, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     'Demo data for sprint analytics, loaded ${flyway:timestamp}', 'Demo: Online Shop',
     'Sell products online', 'admin@agile.local', 900001),
    (900002, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     'Demo data for sprint analytics, loaded ${flyway:timestamp}', 'Demo: Mobile App',
     'Release the first version of the mobile app', 'admin@agile.local', 900002);

INSERT INTO users (project_id, userids) VALUES
    (900001, 'admin@agile.local'),
    (900001, 'developer@agile.local'),
    (900002, 'admin@agile.local');

INSERT INTO sprint (sprintid, created_by, created_date, last_modified_by, last_modified_date,
                    active, is_done, name, sprint_goal, start_date, projectid, started_at, ended_at) VALUES
    (900011, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     FALSE, TRUE, 'Sprint 1', 'Browse and buy products',
     CURRENT_TIMESTAMP - INTERVAL '36' DAY, 900001, CURRENT_TIMESTAMP - INTERVAL '36' DAY, CURRENT_TIMESTAMP - INTERVAL '22' DAY),
    (900012, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     FALSE, TRUE, 'Sprint 2', 'Checkout',
     CURRENT_TIMESTAMP - INTERVAL '21' DAY, 900001, CURRENT_TIMESTAMP - INTERVAL '21' DAY, CURRENT_TIMESTAMP - INTERVAL '7' DAY),
    (900013, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     TRUE, FALSE, 'Sprint 3', 'Payments and orders',
     CURRENT_TIMESTAMP - INTERVAL '6' DAY, 900001, CURRENT_TIMESTAMP - INTERVAL '6' DAY, NULL),
    (900014, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     FALSE, FALSE, 'Sprint 4', 'Not planned yet',
     CURRENT_TIMESTAMP + INTERVAL '8' DAY, 900001, NULL, NULL),
    (900021, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     FALSE, TRUE, 'Sprint 1', 'Sign in and notifications',
     CURRENT_TIMESTAMP - INTERVAL '30' DAY, 900002, CURRENT_TIMESTAMP - INTERVAL '30' DAY, CURRENT_TIMESTAMP - INTERVAL '16' DAY),
    (900022, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP,
     TRUE, FALSE, 'Sprint 2', 'Offline mode',
     CURRENT_TIMESTAMP - INTERVAL '3' DAY, 900002, CURRENT_TIMESTAMP - INTERVAL '3' DAY, NULL);

INSERT INTO issue (issueid, created_by, created_date, last_modified_by, last_modified_date, assigneeid,
                   description, estimation, name, projectid, reporterid,
                   issue_priorityid, issue_statusid, issue_typeid, sprintid) VALUES
    (900101, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'List products with photos and prices', 5, 'Product catalogue page', 900001, 'admin@agile.local', 2, 5, 1, NULL),
    (900102, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Search products by name', 3, 'Product search', 900001, 'admin@agile.local', 3, 5, 1, NULL),
    (900103, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Add, remove and count products in the cart', 8, 'Shopping cart', 900001, 'admin@agile.local', 2, 5, 1, NULL),
    (900104, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Cart total is rounded down', 2, 'Fix price rounding in cart', 900001, 'admin@agile.local', 1, 5, 2, NULL),
    (900105, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Build and test every push', NULL, 'Set up CI pipeline', 900001, 'admin@agile.local', 4, 5, 3, NULL),
    (900106, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Images of some products are not shown', 3, 'Fix broken product images', 900001, 'admin@agile.local', 1, 5, 2, NULL),
    (900107, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, NULL,
     'Save products for later', 5, 'Wishlist', 900001, 'admin@agile.local', 4, 1, 1, NULL),
    (900108, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Collect delivery address and contact data', 5, 'Checkout form', 900001, 'admin@agile.local', 2, 5, 1, NULL),
    (900109, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Pay for the order online', 8, 'Online payment integration', 900001, 'admin@agile.local', 1, 2, 1, 900013),
    (900110, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Send an email after the order is placed', 3, 'Order confirmation email', 900001, 'admin@agile.local', 3, 5, 1, NULL),
    (900111, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Bump libraries to current versions', NULL, 'Update dependencies', 900001, 'admin@agile.local', 5, 5, 3, NULL),
    (900112, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Show previous orders of the customer', 5, 'Order history', 900001, 'admin@agile.local', 3, 5, 1, 900013),
    (900113, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Apply a discount code at checkout', 3, 'Discount codes', 900001, 'admin@agile.local', 3, 3, 1, 900013),
    (900114, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Total is not updated after removing an item', 2, 'Fix cart total after removing item', 900001, 'admin@agile.local', 2, 5, 2, 900013),
    (900115, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Describe how to deploy the shop', NULL, 'Write deployment guide', 900001, 'admin@agile.local', 4, 1, 3, 900013),
    (900116, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'developer@agile.local',
     'Payment fails after 30 seconds', 5, 'Fix payment timeout', 900001, 'admin@agile.local', 1, 4, 2, 900013),
    (900117, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, NULL,
     'Customers rate and review products', 3, 'Product reviews', 900001, 'admin@agile.local', 4, 1, 1, NULL),
    (900201, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Sign in with email and password', 3, 'Login screen', 900002, 'admin@agile.local', 2, 5, 1, NULL),
    (900202, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Notify users about new messages', 5, 'Push notifications', 900002, 'admin@agile.local', 3, 5, 1, NULL),
    (900203, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Use the app without network access', 8, 'Offline mode', 900002, 'admin@agile.local', 2, 2, 1, 900022),
    (900204, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'App closes right after start on older phones', NULL, 'Fix crash on app start', 900002, 'admin@agile.local', 1, 5, 2, NULL),
    (900205, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local',
     'Dark colour theme', 2, 'Dark mode', 900002, 'admin@agile.local', 4, 5, 1, 900022),
    (900206, 'admin@agile.local', LOCALTIMESTAMP, 'admin@agile.local', LOCALTIMESTAMP, NULL,
     'Screenshots and description for the store', NULL, 'Prepare store listing', 900002, 'admin@agile.local', 4, 1, 3, 900022);

INSERT INTO backlog_issues (backlog_backlogid, issues_issueid) VALUES
    (900001, 900101), (900001, 900102), (900001, 900103), (900001, 900104), (900001, 900105),
    (900001, 900106), (900001, 900107), (900001, 900108), (900001, 900109), (900001, 900110),
    (900001, 900111), (900001, 900112), (900001, 900113), (900001, 900114), (900001, 900115),
    (900001, 900116), (900001, 900117),
    (900002, 900201), (900002, 900202), (900002, 900203), (900002, 900204), (900002, 900205),
    (900002, 900206);

INSERT INTO sprint_issue_event (id, sprint_id, issue_id, type, estimation, occurred_at) VALUES
    (900501, 900011, 900101, 'SCOPE_AT_START', 5, CURRENT_TIMESTAMP - INTERVAL '36' DAY),
    (900502, 900011, 900102, 'SCOPE_AT_START', 3, CURRENT_TIMESTAMP - INTERVAL '36' DAY),
    (900503, 900011, 900103, 'SCOPE_AT_START', 8, CURRENT_TIMESTAMP - INTERVAL '36' DAY),
    (900504, 900011, 900104, 'SCOPE_AT_START', 2, CURRENT_TIMESTAMP - INTERVAL '36' DAY),
    (900505, 900011, 900105, 'SCOPE_AT_START', NULL, CURRENT_TIMESTAMP - INTERVAL '36' DAY),
    (900506, 900011, 900107, 'SCOPE_AT_START', 5, CURRENT_TIMESTAMP - INTERVAL '36' DAY),
    (900507, 900011, 900101, 'COMPLETED', 5, CURRENT_TIMESTAMP - INTERVAL '33' DAY),
    (900508, 900011, 900106, 'ADDED', 3, CURRENT_TIMESTAMP - INTERVAL '31' DAY),
    (900509, 900011, 900102, 'COMPLETED', 3, CURRENT_TIMESTAMP - INTERVAL '30' DAY),
    (900510, 900011, 900107, 'REMOVED', 5, CURRENT_TIMESTAMP - INTERVAL '29' DAY),
    (900511, 900011, 900105, 'COMPLETED', NULL, CURRENT_TIMESTAMP - INTERVAL '28' DAY),
    (900512, 900011, 900103, 'COMPLETED', 8, CURRENT_TIMESTAMP - INTERVAL '25' DAY),
    (900513, 900011, 900106, 'COMPLETED', 3, CURRENT_TIMESTAMP - INTERVAL '23' DAY),

    (900514, 900012, 900104, 'SCOPE_AT_START', 2, CURRENT_TIMESTAMP - INTERVAL '21' DAY),
    (900515, 900012, 900108, 'SCOPE_AT_START', 5, CURRENT_TIMESTAMP - INTERVAL '21' DAY),
    (900516, 900012, 900109, 'SCOPE_AT_START', 8, CURRENT_TIMESTAMP - INTERVAL '21' DAY),
    (900517, 900012, 900110, 'SCOPE_AT_START', 3, CURRENT_TIMESTAMP - INTERVAL '21' DAY),
    (900518, 900012, 900111, 'SCOPE_AT_START', NULL, CURRENT_TIMESTAMP - INTERVAL '21' DAY),
    (900519, 900012, 900104, 'COMPLETED', 2, CURRENT_TIMESTAMP - INTERVAL '19' DAY),
    (900520, 900012, 900108, 'COMPLETED', 5, CURRENT_TIMESTAMP - INTERVAL '15' DAY),
    (900521, 900012, 900111, 'COMPLETED', NULL, CURRENT_TIMESTAMP - INTERVAL '12' DAY),
    (900522, 900012, 900110, 'COMPLETED', 3, CURRENT_TIMESTAMP - INTERVAL '10' DAY),

    (900523, 900013, 900109, 'SCOPE_AT_START', 8, CURRENT_TIMESTAMP - INTERVAL '6' DAY),
    (900524, 900013, 900112, 'SCOPE_AT_START', 5, CURRENT_TIMESTAMP - INTERVAL '6' DAY),
    (900525, 900013, 900113, 'SCOPE_AT_START', 3, CURRENT_TIMESTAMP - INTERVAL '6' DAY),
    (900526, 900013, 900114, 'SCOPE_AT_START', 2, CURRENT_TIMESTAMP - INTERVAL '6' DAY),
    (900527, 900013, 900115, 'SCOPE_AT_START', NULL, CURRENT_TIMESTAMP - INTERVAL '6' DAY),
    (900528, 900013, 900117, 'SCOPE_AT_START', 3, CURRENT_TIMESTAMP - INTERVAL '6' DAY),
    (900529, 900013, 900117, 'REMOVED', 3, CURRENT_TIMESTAMP - INTERVAL '4' DAY),
    (900530, 900013, 900112, 'COMPLETED', 5, CURRENT_TIMESTAMP - INTERVAL '3' DAY),
    (900531, 900013, 900116, 'ADDED', 5, CURRENT_TIMESTAMP - INTERVAL '2' DAY),
    (900532, 900013, 900114, 'COMPLETED', 2, CURRENT_TIMESTAMP - INTERVAL '1' MINUTE),

    (900533, 900021, 900201, 'SCOPE_AT_START', 3, CURRENT_TIMESTAMP - INTERVAL '30' DAY),
    (900534, 900021, 900202, 'SCOPE_AT_START', 5, CURRENT_TIMESTAMP - INTERVAL '30' DAY),
    (900535, 900021, 900203, 'SCOPE_AT_START', 8, CURRENT_TIMESTAMP - INTERVAL '30' DAY),
    (900536, 900021, 900201, 'COMPLETED', 3, CURRENT_TIMESTAMP - INTERVAL '28' DAY),
    (900537, 900021, 900204, 'ADDED', NULL, CURRENT_TIMESTAMP - INTERVAL '27' DAY),
    (900538, 900021, 900202, 'COMPLETED', 5, CURRENT_TIMESTAMP - INTERVAL '24' DAY),
    (900539, 900021, 900204, 'COMPLETED', NULL, CURRENT_TIMESTAMP - INTERVAL '20' DAY),

    (900540, 900022, 900203, 'SCOPE_AT_START', 8, CURRENT_TIMESTAMP - INTERVAL '3' DAY),
    (900541, 900022, 900205, 'SCOPE_AT_START', 2, CURRENT_TIMESTAMP - INTERVAL '3' DAY),
    (900542, 900022, 900206, 'SCOPE_AT_START', NULL, CURRENT_TIMESTAMP - INTERVAL '3' DAY),
    (900543, 900022, 900205, 'COMPLETED', 2, CURRENT_TIMESTAMP - INTERVAL '1' DAY);
