package com.egeprep.dto;

import com.egeprep.model.AssignmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public class CabinetDtos {

    public record CreateGroupRequest(@NotBlank @Size(max = 255) String name) {}

    public record GroupSummary(
            Long id,
            String name,
            String joinCode,
            int memberCount,
            int activeAssignmentCount
    ) {}

    public record GroupMemberRow(
            Long userId,
            String displayName,
            String email,
            Integer lastPercent
    ) {}

    public record GroupDetail(
            Long id,
            String name,
            String joinCode,
            List<GroupMemberRow> members
    ) {}

    public record CreateAssignmentRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull Long groupId,
            LocalDate deadline,
            @NotEmpty List<Long> subtopicIds
    ) {}

    public record AssignmentSummary(
            Long id,
            String title,
            String groupName,
            Long groupId,
            LocalDate deadline,
            AssignmentStatus status,
            int subtopicCount,
            int completedCount,
            int memberCount
    ) {}

    public record StudentAssignmentRow(
            Long id,
            String title,
            String groupName,
            LocalDate deadline,
            AssignmentStatus status,
            int subtopicCount,
            boolean completed,
            Integer percent
    ) {}

    public record JoinGroupRequest(@NotBlank String joinCode) {}

    public record StudentGroupSummary(
            Long id,
            String name,
            String teacherName,
            int memberCount,
            int activeAssignmentCount
    ) {}

    public record ClassmateRow(
            Long userId,
            String displayName,
            Integer lastPercent
    ) {}

    public record StudentGroupDetail(
            Long id,
            String name,
            String teacherName,
            int memberCount,
            List<ClassmateRow> classmates
    ) {}

    public record OverviewMetrics(
            int groupCount,
            int studentCount,
            int activeAssignments,
            int completedAssignments
    ) {}

    public record AssignmentStats(
            Long assignmentId,
            String title,
            String groupName,
            Long groupId,
            boolean generalStats,
            int memberCount,
            int completedCount,
            int avgPercent,
            List<StudentStatsRow> students,
            List<TopicHeatColumn> topicColumns,
            List<List<String>> heatMap,
            List<List<List<SubtopicStatItem>>> subtopicCells
    ) {}

    public record StudentStatsRow(
            Long userId,
            String displayName,
            boolean completed,
            Integer percent,
            List<Integer> topicPercents
    ) {}

    public record TopicHeatColumn(String key, String label) {}

    public record SubtopicStatItem(
            Long subtopicId,
            String subtopicName,
            boolean attempted,
            int correctCount,
            int totalCount,
            int percent
    ) {}

    public record SubtopicResultItem(Long subtopicId, boolean correct) {}
}
