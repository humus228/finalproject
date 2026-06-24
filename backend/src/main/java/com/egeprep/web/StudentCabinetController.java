package com.egeprep.web;

import com.egeprep.dto.CabinetDtos;
import com.egeprep.security.AuthUserDetails;
import com.egeprep.service.TeacherCabinetService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/student/cabinet")
public class StudentCabinetController {

    private final TeacherCabinetService cabinetService;

    public StudentCabinetController(TeacherCabinetService cabinetService) {
        this.cabinetService = cabinetService;
    }

    @GetMapping("/groups")
    public List<CabinetDtos.StudentGroupSummary> groups(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user
    ) {
        return cabinetService.listStudentGroups(user.id());
    }

    @GetMapping("/groups/{groupId}")
    public CabinetDtos.StudentGroupDetail group(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long groupId
    ) {
        return cabinetService.getStudentGroup(user.id(), groupId);
    }

    @GetMapping("/assignments")
    public List<CabinetDtos.StudentAssignmentRow> assignments(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user
    ) {
        return cabinetService.listStudentAssignments(user.id());
    }

    @GetMapping("/assignments/{assignmentId}/stats")
    public CabinetDtos.AssignmentStats assignmentStats(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long assignmentId
    ) {
        return cabinetService.getStudentAssignmentStats(user.id(), assignmentId);
    }

    @GetMapping("/groups/{groupId}/stats/general")
    public CabinetDtos.AssignmentStats generalStats(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long groupId
    ) {
        return cabinetService.getStudentGeneralStats(user.id(), groupId);
    }

    @GetMapping("/stats/personal")
    public CabinetDtos.AssignmentStats personalStats(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user
    ) {
        return cabinetService.getStudentPersonalStats(user.id());
    }

    @PostMapping("/groups/join")
    public void joinGroup(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @Valid @RequestBody CabinetDtos.JoinGroupRequest body
    ) {
        cabinetService.joinGroup(user.id(), body.joinCode());
    }
}
