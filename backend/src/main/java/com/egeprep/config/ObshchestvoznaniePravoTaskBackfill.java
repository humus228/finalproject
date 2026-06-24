package com.egeprep.config;

import com.egeprep.model.Subject;
import com.egeprep.model.Subtopic;
import com.egeprep.model.Task;
import com.egeprep.model.Topic;
import com.egeprep.repo.SubjectRepository;
import com.egeprep.repo.SubtopicRepository;
import com.egeprep.repo.TaskRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ObshchestvoznaniePravoTaskBackfill {

    private static final String SUBJECT_SLUG = "obshchestvoznanie-pravo";
    private static final Pattern TOPIC_NUM = Pattern.compile("^(5\\.\\d+)\\.");

    private final SubjectRepository subjectRepository;
    private final SubtopicRepository subtopicRepository;
    private final TaskRepository taskRepository;
    private final ObjectMapper objectMapper;

    public ObshchestvoznaniePravoTaskBackfill(
            SubjectRepository subjectRepository,
            SubtopicRepository subtopicRepository,
            TaskRepository taskRepository,
            ObjectMapper objectMapper
    ) {
        this.subjectRepository = subjectRepository;
        this.subtopicRepository = subtopicRepository;
        this.taskRepository = taskRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void run() throws Exception {
        Subject subject = subjectRepository.findBySlug(SUBJECT_SLUG).orElse(null);
        if (subject == null) {
            return;
        }

        ClassPathResource resource = new ClassPathResource("seed/obshchestvoznanie-pravo.json");
        JsonNode root = objectMapper.readTree(resource.getInputStream());

        for (JsonNode topicNode : root.get("topics")) {
            Matcher m = TOPIC_NUM.matcher(topicNode.get("name").asText());
            if (!m.find()) {
                continue;
            }
            int topicNum = Integer.parseInt(m.group(1).substring(2));
            if (topicNum < 1 || topicNum > 20) {
                continue;
            }

            String topicSlug = topicSlug(topicNode.get("name").asText(), 0);
            Topic topic = subject.getTopics().stream()
                    .filter(t -> topicSlug.equals(t.getSlug()))
                    .findFirst()
                    .orElse(null);
            if (topic == null) {
                continue;
            }

            syncMissingSubtopics(topic, topicNode.get("subtopics"));

            JsonNode subtopics = topicNode.get("subtopics");
            for (int si = 0; si < subtopics.size(); si++) {
                JsonNode subNode = subtopics.get(si);
                if (!subNode.isObject() || !subNode.has("task")) {
                    continue;
                }
                String subtopicName = subNode.get("name").asText();
                final int sortOrder = si;
                Subtopic subtopic = topic.getSubtopics().stream()
                        .filter(s -> s.getSortOrder() == sortOrder && subtopicName.equals(s.getName()))
                        .findFirst()
                        .orElse(null);
                if (subtopic == null) {
                    continue;
                }

                JsonNode taskNode = subNode.get("task");
                if (taskRepository.countBySubtopicId(subtopic.getId()) == 0) {
                    Task task = ObshchestvoznaniePravoSeedHelper.buildTask(subtopic, taskNode, objectMapper);
                    subtopic.getTasks().add(task);
                    subtopicRepository.save(subtopic);
                    continue;
                }

                if (topicNum >= 5) {
                    Task task = subtopic.getTasks().stream().findFirst().orElse(null);
                    if (task != null) {
                        ObshchestvoznaniePravoSeedHelper.updateTaskFromSeed(task, taskNode, objectMapper);
                        taskRepository.save(task);
                    }
                }
            }
        }
    }

    private static String topicSlug(String topicName, int fallbackIndex) {
        Matcher m = TOPIC_NUM.matcher(topicName);
        if (m.find()) {
            return "5-" + m.group(1).substring(2);
        }
        return "topic-" + fallbackIndex;
    }

    private void syncMissingSubtopics(Topic topic, JsonNode subtopicsNode) {
        List<Subtopic> ordered = topic.getSubtopics().stream()
                .sorted(Comparator.comparingInt(Subtopic::getSortOrder))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));

        for (int jsonIdx = 0; jsonIdx < subtopicsNode.size(); jsonIdx++) {
            String jsonName = subtopicName(subtopicsNode.get(jsonIdx));
            if (jsonIdx < ordered.size() && jsonName.equals(ordered.get(jsonIdx).getName())) {
                continue;
            }
            if (jsonIdx + 1 < ordered.size() && jsonName.equals(ordered.get(jsonIdx + 1).getName())) {
                Subtopic inserted = new Subtopic();
                inserted.setTopic(topic);
                inserted.setName(jsonName);
                inserted.setSortOrder(jsonIdx);
                topic.getSubtopics().add(inserted);
                ordered.add(jsonIdx, inserted);
                for (int shiftIdx = jsonIdx + 1; shiftIdx < ordered.size(); shiftIdx++) {
                    ordered.get(shiftIdx).setSortOrder(shiftIdx);
                }
                subtopicRepository.save(inserted);
            }
        }
    }

    private static String subtopicName(JsonNode subNode) {
        return subNode.isTextual() ? subNode.asText() : subNode.get("name").asText();
    }
}
