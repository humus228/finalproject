package com.egeprep.web;

import com.egeprep.dto.CabinetDtos;
import com.egeprep.dto.TaskDtos;
import com.egeprep.security.AuthUserDetails;
import com.egeprep.service.TeacherCabinetService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student")
public class StudentAssignmentController {

    private final TeacherCabinetService cabinetService;

    public StudentAssignmentController(TeacherCabinetService cabinetService) {
        this.cabinetService = cabinetService;
    }

    @PostMapping("/assignments/{assignmentId}/variant")
    public TaskDtos.VariantBuildResponse buildVariant(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long assignmentId
    ) {
        return cabinetService.buildAssignmentVariant(user.id(), assignmentId);
    }

    @PostMapping("/assignments/{assignmentId}/submit")
    public TaskDtos.VariantSubmitResponse submit(
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user,
            @PathVariable Long assignmentId,
            @Valid @RequestBody TaskDtos.VariantSubmitRequest body
    ) {
        return cabinetService.submitAssignment(user.id(), assignmentId, body);
    }
}
