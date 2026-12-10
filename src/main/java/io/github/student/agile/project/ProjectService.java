package io.github.student.agile.project;


import java.util.List;

interface ProjectService {

    ProjectDetailsDTO getProjectDetails(Integer projectID);
    ProjectDTO createProject(ProjectDTO projectDTO);
    ProjectDTO updateProject(ProjectDTO projectDTO);
    ProjectDTO deleteProject(Integer projectID);
    List<ProjectDTO> getAllProjects();
    void associateUserWithProject(String email, Integer projectID);
    void deleteUserFromProject(String uuid, Integer projectID);
    void deleteUserFromAllProjects(String uuid);
}
