package com.egeprep.config;

import com.egeprep.model.Subject;
import com.egeprep.model.Subtopic;
import com.egeprep.model.Task;
import com.egeprep.model.TaskOption;
import com.egeprep.model.TaskType;
import com.egeprep.model.Topic;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ObshchestvoznaniePravoSeedHelper {

    private static final Pattern TOPIC_NUM = Pattern.compile("^(5\\.\\d+)\\.");

    private ObshchestvoznaniePravoSeedHelper() {
    }

    static Subject buildSubject(JsonNode root, long existingSubjects, ObjectMapper objectMapper) throws Exception {
        Subject subject = new Subject();
        subject.setName(root.get("name").asText());
        subject.setSlug("obshchestvoznanie-pravo");
        subject.setSortOrder((int) existingSubjects);

        JsonNode topics = root.get("topics");
        for (int ti = 0; ti < topics.size(); ti++) {
            JsonNode topicNode = topics.get(ti);
            String topicName = topicNode.get("name").asText();

            Topic topic = new Topic();
            topic.setSubject(subject);
            topic.setName(topicName);
            topic.setSlug(topicSlug(topicName, ti));
            topic.setSortOrder(ti);
            subject.getTopics().add(topic);

            JsonNode subtopics = topicNode.get("subtopics");
            for (int si = 0; si < subtopics.size(); si++) {
                JsonNode subNode = subtopics.get(si);
                String subtopicName = subNode.isTextual() ? subNode.asText() : subNode.get("name").asText();

                Subtopic subtopic = new Subtopic();
                subtopic.setTopic(topic);
                subtopic.setName(subtopicName);
                subtopic.setSortOrder(si);
                topic.getSubtopics().add(subtopic);

                if (subNode.isObject() && subNode.has("task")) {
                    Task task = buildTask(subtopic, subNode.get("task"), objectMapper);
                    subtopic.getTasks().add(task);
                }
            }
        }
        return subject;
    }

    static Task buildTask(Subtopic subtopic, JsonNode taskNode, ObjectMapper objectMapper) throws Exception {
        TaskType type = TaskType.valueOf(taskNode.get("type").asText());
        Task task = new Task();
        task.setSubtopic(subtopic);
        task.setType(type);
        task.setQuestionText(taskNode.get("questionText").asText());
        if (taskNode.hasNonNull("explanation")) {
            task.setExplanation(taskNode.get("explanation").asText());
        }

        if (type == TaskType.MULTIPLE_CHOICE) {
            task.setCorrectOptionIndex(taskNode.get("correctOptionIndex").asInt());
            JsonNode options = taskNode.get("options");
            for (int i = 0; i < options.size(); i++) {
                TaskOption option = new TaskOption();
                option.setTask(task);
                option.setOrderIndex(i);
                option.setOptionText(options.get(i).asText());
                task.getOptions().add(option);
            }
        } else {
            List<String> answers = objectMapper.convertValue(
                    taskNode.get("correctAnswers"),
                    new TypeReference<>() {}
            );
            task.setCorrectAnswersJson(objectMapper.writeValueAsString(answers));
        }
        return task;
    }

    static void updateTaskFromSeed(Task task, JsonNode taskNode, ObjectMapper objectMapper) throws Exception {
        task.setQuestionText(taskNode.get("questionText").asText());
        if (taskNode.hasNonNull("explanation")) {
            task.setExplanation(taskNode.get("explanation").asText());
        } else {
            task.setExplanation(null);
        }

        TaskType type = TaskType.valueOf(taskNode.get("type").asText());
        task.setType(type);
        task.getOptions().clear();

        if (type == TaskType.MULTIPLE_CHOICE) {
            task.setCorrectOptionIndex(taskNode.get("correctOptionIndex").asInt());
            task.setCorrectAnswersJson(null);
            JsonNode options = taskNode.get("options");
            for (int i = 0; i < options.size(); i++) {
                TaskOption option = new TaskOption();
                option.setTask(task);
                option.setOrderIndex(i);
                option.setOptionText(options.get(i).asText());
                task.getOptions().add(option);
            }
        } else {
            task.setCorrectOptionIndex(null);
            List<String> answers = objectMapper.convertValue(
                    taskNode.get("correctAnswers"),
                    new TypeReference<>() {}
            );
            task.setCorrectAnswersJson(objectMapper.writeValueAsString(answers));
        }
    }

    static String topicSlug(String topicName, int fallbackIndex) {
        Matcher m = TOPIC_NUM.matcher(topicName);
        if (m.find()) {
            return "5-" + m.group(1).substring(2);
        }
        return "topic-" + fallbackIndex;
    }
}
