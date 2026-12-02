-- Demo data for manual testing of the sprint analytics module (WF-1 - WF-7).
-- Loaded only with the "demo" Spring profile, after data-prod.sql (dictionaries).
--
-- Project 1001 "Demo Shop" with four sprints:
--   1001 Sprint 1 - Catalog   finished, 4 issues DONE (21 SP), 1 issue (3 SP) moved back to the backlog
--   1002 Sprint 2 - Cart      finished, 5 issues DONE (23 SP), 2 issues (8 SP) moved to Sprint 3
--   1003 Sprint 3 - Checkout  active, 3 of 7 issues DONE (16 of 31 SP)
--   1004 Sprint 4 - Accounts  planned, no start date yet: it can be started right after Sprint 3 is stopped
-- plus three issues left in the product backlog.
--
-- Dates are relative to the day the data is first loaded, so the active sprint always covers "today".
-- Every insert is idempotent (fixed IDs from 1001 up, ON CONFLICT DO NOTHING), so restarting the
-- application keeps the data unchanged. To load fresh dates, drop the volume: docker compose down -v
--
-- Completion day of a DONE issue is its last_modified_date (see SprintMetricsCalculator).
-- Status IDs: 1 TO_DO, 2 IN_PROGRESS, 3 CODE_REVIEW, 4 IN_TESTS, 5 DONE.
-- Type IDs: 1 USER_STORY, 2 BUG, 3 TO_DO. Priority IDs: 1 CRITICAL .. 5 TRIVIAL.

INSERT INTO backlog (backlogid, created_by, created_date, last_modified_by, last_modified_date)
VALUES (1001, 'admin@agile.local', CURRENT_DATE - 45 + TIME '09:00', 'admin@agile.local', CURRENT_DATE - 45 + TIME '09:00')
ON CONFLICT (backlogid) DO NOTHING;

INSERT INTO project (projectid, name, description, project_goal, project_owner, backlogid,
                     created_by, created_date, last_modified_by, last_modified_date)
VALUES (1001, 'Demo Shop', 'Online shop used as demo data for sprint analytics',
        'Release a working checkout before the end of the quarter', 'admin@agile.local', 1001,
        'admin@agile.local', CURRENT_DATE - 45 + TIME '09:00', 'admin@agile.local', CURRENT_DATE - 45 + TIME '09:00')
ON CONFLICT (projectid) DO NOTHING;

INSERT INTO users (project_id, userids)
SELECT 1001, 'admin@agile.local'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE project_id = 1001 AND userids = 'admin@agile.local');

INSERT INTO users (project_id, userids)
SELECT 1001, 'developer@agile.local'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE project_id = 1001 AND userids = 'developer@agile.local');

-- Sprints. Finished sprints keep the snapshot of incomplete work taken by stopSprint.
INSERT INTO sprint (sprintid, name, sprint_goal, projectid, start_date, end_date, active, is_done,
                    initial_issue_count, initial_estimation, incomplete_issue_count, incomplete_estimation,
                    created_by, created_date, last_modified_by, last_modified_date)
VALUES
    (1001, 'Sprint 1 - Catalog', 'Customers can browse and search products', 1001,
     (CURRENT_DATE - 42 + TIME '09:00') AT TIME ZONE 'UTC', (CURRENT_DATE - 29 + TIME '17:00') AT TIME ZONE 'UTC',
     FALSE, TRUE, 5, 24, 1, 3,
     'admin@agile.local', CURRENT_DATE - 43 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 29 + TIME '17:00'),
    (1002, 'Sprint 2 - Cart', 'Customers can collect products in a cart', 1001,
     (CURRENT_DATE - 28 + TIME '09:00') AT TIME ZONE 'UTC', (CURRENT_DATE - 15 + TIME '17:00') AT TIME ZONE 'UTC',
     FALSE, TRUE, 7, 31, 2, 8,
     'admin@agile.local', CURRENT_DATE - 29 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 15 + TIME '17:00'),
    (1003, 'Sprint 3 - Checkout', 'Customers can place and pay for an order', 1001,
     (CURRENT_DATE - 9 + TIME '09:00') AT TIME ZONE 'UTC', (CURRENT_DATE + 4 + TIME '17:00') AT TIME ZONE 'UTC',
     TRUE, FALSE, 7, 31, NULL, NULL,
     'admin@agile.local', CURRENT_DATE - 10 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 9 + TIME '09:00'),
    (1004, 'Sprint 4 - Accounts', 'Customers can register and manage their account', 1001,
     NULL, NULL,
     FALSE, FALSE, NULL, NULL, NULL, NULL,
     'admin@agile.local', CURRENT_DATE - 2 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 2 + TIME '10:00')
ON CONFLICT (sprintid) DO NOTHING;

-- Issues. Columns: id, name, description, estimation, type, priority, status, sprint, assignee, created, last modified.
INSERT INTO issue (issueid, name, description, estimation, issue_typeid, issue_priorityid, issue_statusid, sprintid,
                   projectid, reporterid, assigneeid, created_by, created_date, last_modified_by, last_modified_date)
VALUES
    -- Sprint 1 (finished): DONE issues stay in the sprint
    (1001, 'Product list page', 'Paginated list of all products', 5, 1, 2, 5, 1001,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 44 + TIME '10:00', 'developer@agile.local', CURRENT_DATE - 38 + TIME '14:00'),
    (1002, 'Product details page', 'Description, photos and price of one product', 3, 1, 3, 5, 1001,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 44 + TIME '10:05', 'developer@agile.local', CURRENT_DATE - 36 + TIME '14:00'),
    (1003, 'Category filter', 'Filter the product list by category', 5, 1, 3, 5, 1001,
     1001, 'admin@agile.local', 'admin@agile.local', 'admin@agile.local', CURRENT_DATE - 44 + TIME '10:10', 'admin@agile.local', CURRENT_DATE - 33 + TIME '14:00'),
    (1004, 'Search by product name', 'Full text search in product names', 8, 1, 2, 5, 1001,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 44 + TIME '10:15', 'developer@agile.local', CURRENT_DATE - 30 + TIME '14:00'),

    -- Not finished in Sprint 1, moved back to the backlog, then DONE in Sprint 2
    (1005, 'Fix price rounding', 'Prices with three decimal places are rounded down', 3, 2, 1, 5, 1002,
     1001, 'developer@agile.local', 'developer@agile.local', 'developer@agile.local', CURRENT_DATE - 40 + TIME '11:00', 'developer@agile.local', CURRENT_DATE - 27 + TIME '14:00'),

    -- Sprint 2 (finished)
    (1006, 'Add product to cart', 'Button on the product page adds it to the cart', 5, 1, 2, 5, 1002,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 30 + TIME '10:00', 'developer@agile.local', CURRENT_DATE - 25 + TIME '14:00'),
    (1007, 'Cart summary', 'Items, quantities and total price of the cart', 5, 1, 3, 5, 1002,
     1001, 'admin@agile.local', 'admin@agile.local', 'admin@agile.local', CURRENT_DATE - 30 + TIME '10:05', 'admin@agile.local', CURRENT_DATE - 22 + TIME '14:00'),
    (1008, 'Discount codes', 'Percentage and fixed amount discount codes', 8, 1, 3, 5, 1002,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 30 + TIME '10:10', 'developer@agile.local', CURRENT_DATE - 19 + TIME '14:00'),
    (1009, 'Remove product from cart', 'Remove one item or clear the whole cart', 2, 3, 4, 5, 1002,
     1001, 'admin@agile.local', 'admin@agile.local', 'admin@agile.local', CURRENT_DATE - 30 + TIME '10:15', 'admin@agile.local', CURRENT_DATE - 17 + TIME '14:00'),

    -- Not finished in Sprint 2, carried over and DONE in Sprint 3 (active)
    (1010, 'Checkout form', 'Shipping address and contact details', 5, 1, 2, 5, 1003,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 30 + TIME '10:20', 'developer@agile.local', CURRENT_DATE - 7 + TIME '14:00'),
    (1011, 'Order confirmation email', 'Email with the order summary after checkout', 3, 1, 3, 5, 1003,
     1001, 'admin@agile.local', 'admin@agile.local', 'admin@agile.local', CURRENT_DATE - 30 + TIME '10:25', 'admin@agile.local', CURRENT_DATE - 5 + TIME '14:00'),

    -- Sprint 3 (active)
    (1012, 'Payment gateway integration', 'Card and BLIK payments through the payment provider', 8, 1, 1, 5, 1003,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 12 + TIME '10:00', 'developer@agile.local', CURRENT_DATE - 2 + TIME '14:00'),
    (1013, 'Delivery options', 'Courier, parcel locker and pickup in store', 5, 1, 3, 3, 1003,
     1001, 'admin@agile.local', 'developer@agile.local', 'admin@agile.local', CURRENT_DATE - 12 + TIME '10:05', 'developer@agile.local', CURRENT_DATE - 1 + TIME '12:00'),
    (1014, 'Invoice PDF', 'Generate a PDF invoice for a paid order', 3, 3, 4, 2, 1003,
     1001, 'admin@agile.local', 'admin@agile.local', 'admin@agile.local', CURRENT_DATE - 12 + TIME '10:10', 'admin@agile.local', CURRENT_DATE - 1 + TIME '15:00'),
    (1015, 'Order history', 'List of past orders on the account page', 5, 1, 4, 1, 1003,
     1001, 'admin@agile.local', NULL, 'admin@agile.local', CURRENT_DATE - 12 + TIME '10:15', 'admin@agile.local', CURRENT_DATE - 12 + TIME '10:15'),
    (1016, 'Checkout crashes on empty cart', 'Server error 500 when the cart has no items', 2, 2, 1, 4, 1003,
     1001, 'developer@agile.local', 'developer@agile.local', 'developer@agile.local', CURRENT_DATE - 6 + TIME '09:30', 'developer@agile.local', CURRENT_DATE - 1 + TIME '16:00'),

    -- Sprint 4 (planned)
    (1017, 'User registration', 'Sign up with email and password', 5, 1, 2, 1, 1004,
     1001, 'admin@agile.local', NULL, 'admin@agile.local', CURRENT_DATE - 3 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 2 + TIME '10:00'),
    (1018, 'Password reset', 'Reset link sent by email', 3, 1, 3, 1, 1004,
     1001, 'admin@agile.local', NULL, 'admin@agile.local', CURRENT_DATE - 3 + TIME '10:05', 'admin@agile.local', CURRENT_DATE - 2 + TIME '10:00'),

    -- Product backlog (no sprint). Issue 1021 has no estimation yet and counts as 0 SP.
    (1019, 'Wishlist', 'Save products for later', 8, 1, 4, 1, NULL,
     1001, 'admin@agile.local', NULL, 'admin@agile.local', CURRENT_DATE - 20 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 20 + TIME '10:00'),
    (1020, 'Product reviews', 'Customers rate and review products', 5, 1, 4, 1, NULL,
     1001, 'admin@agile.local', NULL, 'admin@agile.local', CURRENT_DATE - 20 + TIME '10:05', 'admin@agile.local', CURRENT_DATE - 20 + TIME '10:05'),
    (1021, 'Newsletter sign up', 'Checkbox in the checkout form', NULL, 3, 5, 1, NULL,
     1001, 'admin@agile.local', NULL, 'admin@agile.local', CURRENT_DATE - 4 + TIME '10:00', 'admin@agile.local', CURRENT_DATE - 4 + TIME '10:00')
ON CONFLICT (issueid) DO NOTHING;

-- Every issue of the project belongs to its backlog, as IssueServiceImpl.createIssue does it.
INSERT INTO backlog_issues (backlog_backlogid, issues_issueid)
SELECT 1001, issueid FROM issue WHERE projectid = 1001 AND issueid BETWEEN 1001 AND 1021
ON CONFLICT DO NOTHING;

-- Move the sequences past the demo IDs, so entities created through the API never collide with them.
SELECT setval('backlog_seq', 1100) WHERE (SELECT last_value FROM backlog_seq) < 1100;
SELECT setval('project_seq', 1100) WHERE (SELECT last_value FROM project_seq) < 1100;
SELECT setval('sprint_seq', 1100) WHERE (SELECT last_value FROM sprint_seq) < 1100;
SELECT setval('issue_seq', 1100) WHERE (SELECT last_value FROM issue_seq) < 1100;
