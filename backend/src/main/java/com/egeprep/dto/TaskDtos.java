package com.egeprep.dto;

import com.egeprep.model.TaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public class TaskDtos {

    public record TaskOptionDto(int orderIndex, String optionText) {}

    public record TaskPublicDto(
            Long id,
            Long subtopicId,
            String subjectName,
            String topicName,
            String subtopicName,
            TaskType type,
            String questionText,
            List<TaskOptionDto> options
    ) {}

    public record TaskTeacherDto(
            Long id,
            Long subtopicId,
            TaskType type,
            String questionText,
            Integer correctOptionIndex,
            List<String> correctAnswers,
            String explanation,
            List<TaskOptionDto> options
    ) {}

    public record TaskUpsertRequest(
            @NotNull TaskType type,
            @NotBlank String questionText,
            Integer correctOptionIndex,
            List<String> correctAnswers,
            String explanation,
            List<String> options
    ) {}

    /** Per-subtopic task count for building a variant */
    public record SubtopicAllocation(
            @NotNull Long subtopicId,
            @NotNull Integer count
    ) {}

    public record VariantBuildRequest(
            @NotNull @Size(min = 1) List<SubtopicAllocation> allocations
    ) {}

    public record VariantBuildResponse(List<TaskPublicDto> tasks) {}

    public record ReadyVariantRequest(@NotNull Long subjectId) {}

    public record VariantAnswerItem(Long taskId, Integer selectedIndex, String textAnswer) {}

    public record VariantSubmitRequest(@NotNull List<VariantAnswerItem> answers) {}

    public record VariantResultItem(Long taskId, boolean correct, String explanation) {}

    public record VariantSubmitResponse(int correctCount, int total, List<VariantResultItem> results) {}
}
