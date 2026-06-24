package com.egeprep.service;

import com.egeprep.dto.TopicDtos;
import com.egeprep.model.Subject;
import com.egeprep.model.Subtopic;
import com.egeprep.model.Topic;
import com.egeprep.repo.SubjectRepository;
import com.egeprep.repo.SubtopicRepository;
import com.egeprep.repo.TaskRepository;
import com.egeprep.repo.TopicRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TopicService {

    private final SubjectRepository subjectRepository;
    private final TopicRepository topicRepository;
    private final SubtopicRepository subtopicRepository;
    private final TaskRepository taskRepository;

    public TopicService(SubjectRepository subjectRepository,
                        TopicRepository topicRepository,
                        SubtopicRepository subtopicRepository,
                        TaskRepository taskRepository) {
        this.subjectRepository = subjectRepository;
        this.topicRepository = topicRepository;
        this.subtopicRepository = subtopicRepository;
        this.taskRepository = taskRepository;
    }

    // ── Subjects ────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TopicDtos.SubjectSummary> listSubjects() {
        return subjectRepository.findAll().stream()
                .sorted((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()))
                .map(s -> new TopicDtos.SubjectSummary(
                        s.getId(), s.getName(), s.getSlug(), s.getSortOrder(),
                        s.getTopics().size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public TopicDtos.SubjectDetail getSubject(Long subjectId) {
        Subject s = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Предмет не найден"));
        List<TopicDtos.TopicDetail> topics = s.getTopics().stream()
                .map(t -> toTopicDetail(t))
                .toList();
        return new TopicDtos.SubjectDetail(s.getId(), s.getName(), s.getSlug(), s.getSortOrder(), topics);
    }

    @Transactional
    public TopicDtos.SubjectSummary createSubject(String name, String slug) {
        String cleanSlug = cleanSlug(slug != null && !slug.isBlank() ? slug : name);
        if (subjectRepository.findBySlug(cleanSlug).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Такой slug уже есть");
        }
        int max = (int) subjectRepository.count();
        Subject s = new Subject();
        s.setName(name.trim());
        s.setSlug(cleanSlug);
        s.setSortOrder(max);
        subjectRepository.save(s);
        return new TopicDtos.SubjectSummary(s.getId(), s.getName(), s.getSlug(), s.getSortOrder(), 0);
    }

    // ── Topics ──────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TopicDtos.TopicSummary> listTopics() {
        return topicRepository.findAll().stream()
                .sorted((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()))
                .map(t -> new TopicDtos.TopicSummary(
                        t.getId(),
                        t.getSubject() != null ? t.getSubject().getId() : null,
                        t.getSubject() != null ? t.getSubject().getName() : null,
                        t.getName(), t.getSlug(), t.getSortOrder(),
                        t.getSubtopics().size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public TopicDtos.TopicDetail getTopic(Long topicId) {
        Topic t = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Тема не найдена"));
        return toTopicDetail(t);
    }

    @Transactional
    public TopicDtos.TopicSummary createTopic(Long subjectId, String name, String slug) {
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Предмет не найден"));
        String cleanSlug = cleanSlug(slug != null && !slug.isBlank() ? slug : name);
        if (topicRepository.existsBySubjectIdAndSlug(subjectId, cleanSlug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Такой slug уже есть в этом предмете");
        }
        int ord = topicRepository.findBySubjectIdOrderBySortOrderAsc(subjectId).size();
        Topic t = new Topic();
        t.setSubject(subject);
        t.setName(name.trim());
        t.setSlug(cleanSlug);
        t.setSortOrder(ord);
        topicRepository.save(t);
        return new TopicDtos.TopicSummary(t.getId(), subject.getId(), subject.getName(),
                t.getName(), t.getSlug(), t.getSortOrder(), 0);
    }

    // ── Subtopics ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public TopicDtos.SubtopicContext getSubtopicContext(Long subtopicId) {
        Subtopic s = subtopicRepository.findById(subtopicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Подтема не найдена"));
        Topic topic = s.getTopic();
        Subject subject = topic.getSubject();
        return new TopicDtos.SubtopicContext(
                s.getId(),
                topic.getId(),
                subject != null ? subject.getId() : null,
                subject != null ? subject.getName() : null,
                topic.getName(),
                s.getName());
    }

    @Transactional
    public TopicDtos.SubtopicSummary createSubtopic(Long topicId, String name) {
        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        int ord = subtopicRepository.findByTopicIdOrderBySortOrderAsc(topicId).size();
        Subtopic s = new Subtopic();
        s.setTopic(topic);
        s.setName(name.trim());
        s.setSortOrder(ord);
        subtopicRepository.save(s);
        return new TopicDtos.SubtopicSummary(
                s.getId(),
                topic.getSubject() != null ? topic.getSubject().getId() : null,
                topic.getSubject() != null ? topic.getSubject().getName() : null,
                topic.getId(), topic.getName(),
                s.getName(), s.getSortOrder(), 0);
    }

    // ── helpers ─────────────────────────────────────────────────────

    private TopicDtos.TopicDetail toTopicDetail(Topic t) {
        List<TopicDtos.SubtopicSummary> subs = subtopicRepository
                .findByTopicIdOrderBySortOrderAsc(t.getId()).stream()
                .map(s -> new TopicDtos.SubtopicSummary(
                        s.getId(),
                        t.getSubject() != null ? t.getSubject().getId() : null,
                        t.getSubject() != null ? t.getSubject().getName() : null,
                        t.getId(), t.getName(),
                        s.getName(), s.getSortOrder(),
                        taskRepository.countBySubtopicId(s.getId())))
                .toList();
        return new TopicDtos.TopicDetail(
                t.getId(),
                t.getSubject() != null ? t.getSubject().getId() : null,
                t.getSubject() != null ? t.getSubject().getName() : null,
                t.getName(), t.getSlug(), t.getSortOrder(), subs);
    }

    private String cleanSlug(String raw) {
        String s = raw.trim().toLowerCase()
                .replaceAll("\\s+", "-")
                .replaceAll("[^a-z0-9а-яё-]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        return s.isEmpty() ? "item-" + System.currentTimeMillis() : s;
    }
}
