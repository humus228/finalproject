package com.egeprep.web;

import com.egeprep.dto.CabinetDtos;
import com.egeprep.model.AssignmentStatus;
import com.egeprep.security.AuthUserDetails;
import com.egeprep.service.TeacherCabinetService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teacher/cabinet")
public class TeacherCabinetController {

    private final TeacherCabinetService cabinetService;

    public TeacherCabinetController(TeacherCabinetService cabinetService) {
        this.cabinetService = cabinetService;
    }

    @GetMapping("/overview")
    public CabinetDtos.OverviewMetrics overview(@org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user) {
        return cabinetService.overview(user.id());
    }

    @GetMapping("/groups")
    public List<CabinetDtos.GroupSummary> groups(@org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user) {
        return cabinetService.listGroups(user.id());
    }

    @PostMapping("/groups")
    public CabinetDtos.GroupSummary createGroup(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @Valid @RequestBody CabinetDtos.CreateGroupRequest body
    ) {
        return cabinetService.createGroup(user.id(), body.name());
    }

    @GetMapping("/groups/{groupId}")
    public CabinetDtos.GroupDetail groupDetail(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long groupId
    ) {
        return cabinetService.getGroup(user.id(), groupId);
    }

    @GetMapping("/assignments")
    public List<CabinetDtos.AssignmentSummary> assignments(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @RequestParam(required = false) AssignmentStatus status
    ) {
        return cabinetService.listAssignments(user.id(), status);
    }

    @PostMapping("/assignments")
    public CabinetDtos.AssignmentSummary createAssignment(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @Valid @RequestBody CabinetDtos.CreateAssignmentRequest body
    ) {
        return cabinetService.createAssignment(user.id(), body);
    }

    @PostMapping("/assignments/{assignmentId}/complete")
    public CabinetDtos.AssignmentSummary completeAssignment(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long assignmentId
    ) {
        return cabinetService.completeAssignment(user.id(), assignmentId);
    }

    @GetMapping("/groups/{groupId}/stats/general")
    public CabinetDtos.AssignmentStats groupGeneralStats(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long groupId
    ) {
        return cabinetService.getGroupGeneralStats(user.id(), groupId);
    }

    @GetMapping("/assignments/{assignmentId}/stats")
    public CabinetDtos.AssignmentStats assignmentStats(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long assignmentId
    ) {
        return cabinetService.getAssignmentStats(user.id(), assignmentId);
    }
}
