package io.github.student.agile.core.service;

import io.github.student.agile.core.domain.IssueStatus;
import io.github.student.agile.core.repository.IssueStatusRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class IssueStatusServiceImpl implements IssueStatusService {

    private final IssueStatusRepository issueStatusRepository;

    @Override
    public List<IssueStatus> getAllIssueStatuses() {
        return issueStatusRepository.findAll();
    }
}
