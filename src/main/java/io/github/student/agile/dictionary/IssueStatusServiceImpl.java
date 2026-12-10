package io.github.student.agile.dictionary;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
class IssueStatusServiceImpl implements IssueStatusService {

    private final IssueStatusRepository issueStatusRepository;

    @Override
    public List<IssueStatus> getAllIssueStatuses() {
        return issueStatusRepository.findAll();
    }
}
