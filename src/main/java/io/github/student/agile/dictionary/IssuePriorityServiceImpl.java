package io.github.student.agile.dictionary;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
class IssuePriorityServiceImpl implements IssuePriorityService {

    private final IssuePriorityRepository issuePriorityRepository;

    @Override
    public List<IssuePriority> getAllIssuePriorities() {
        return issuePriorityRepository.findAll();
    }
}
