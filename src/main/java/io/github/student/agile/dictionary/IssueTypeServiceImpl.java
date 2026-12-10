package io.github.student.agile.dictionary;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
class IssueTypeServiceImpl implements IssueTypeService {

    private final IssueTypeRepository issueTypeRepository;

    @Override
    public List<IssueType> getAllIssueTypes() {
        return issueTypeRepository.findAll();
    }
}
