package io.github.student.agile.exception.dictionary;

public interface ExceptionMessages {

    String ISSUE_DOES_NOT_EXISTS = "Issue with given ID does not exists";
    String PROJECT_DOES_NOT_EXISTS = "Project with given ID does not exists";
    String PROJECT_ID_EMPTY = "ProjectID field is empty";
    String PROJECT_NAME_NOT_UNIQUE = "The project name is not unique within the scope of the property";
    String ACTION_NOT_ALLOWED = "Current user is not allowed to perform this action";
    String STATUS_DOES_NOT_EXISTS = "Issue status with given ID does not exists";
    String ISSUE_ALREADY_HAS_SPRINT = "Given issue is assigned to another Sprint";
    String ISSUE_NOT_IN_SPRINT = "Issue with given ID does not belong to the sprint";
    String ISSUE_OF_ANOTHER_PROJECT = "Given issue belongs to another project";
    String DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT = "An issue with status DONE cannot be added to a sprint";
    String SPRINT_DOES_NOT_EXISTS = "Sprint with given ID does not exists";
    String SPRINT_DATE_RANGE_INVALID = "Parameter 'from' must not be after 'to'";
    String INVALID_DATE_PARAMETER = "Parameter '%s' must be a date in format YYYY-MM-DD";
    String ISSUE_TYPE_DOES_NOT_EXISTS = "Issue type with given ID does not exists";
    String ISSUE_PRIORITY_DOES_NOT_EXISTS = "Issue priority with given ID does not exists";
    String NULL_IDENTIFIER = "Identifier cannot be null value";
    String SPRINT_NAME_NOT_UNIQUE = "The sprint name is not unique within the scope of the project";
    String STATUS_FLOW_ORDER_VIOLATION = "The principles of proper status flow violation";
    String SPRINT_START_DATE_IN_THE_FUTURE = "The start sprint date is in the future. It is not allowed to start sprint now";
    String SPRINT_ALREADY_STARTED = "Given Sprint is lasting at this point of time";
    String SPRINT_ALREADY_FINISHED = "Given Sprint is finished and cannot be modified";
    String NO_ACTIVE_SPRINT_IN_PROJECT = "There is no active sprint int the project";
    String ACTIVE_SPRINT_EXISTS = "There is already exists active sprint";
    String IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY = "Status change is impossible because issue is not within active sprint";
    String IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_NOT_ACTIVE = "Status change is impossible because issue does not belong to active sprint";
    String EMPTY_SPRINT = "It is not allowed to start sprint without any issue";
    String COMMENT_DOES_NOT_EXISTS = "Comment with given ID does not exists";
    String FORBIDDEN_COMMENT_ACCESS = "It is not allowed to modify or delete comment of another user";
    String USERS_NUMBER_EXCEEDED = "The maximum number of users has been exceeded";
    String UNEXPECTED_ERROR = "Unexpected server error";
    String ACCESS_DENIED = "Access denied";
    String AUTHENTICATION_REQUIRED = "Authentication is required";
    String ISSUE_NAME_EMPTY = "Issue name cannot be empty";
    String ISSUE_DESCRIPTION_EMPTY = "Issue description cannot be empty";
    String ISSUE_ESTIMATION_NEGATIVE = "Estimation must be greater than or equal to 0";
    String COMMITMENT_RULE_DOES_NOT_EXISTS = "Commitment rule with given ID does not exists";
}
