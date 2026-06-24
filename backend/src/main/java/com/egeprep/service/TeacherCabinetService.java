package com.egeprep.service;

import com.egeprep.dto.CabinetDtos;
import com.egeprep.dto.TaskDtos;
import com.egeprep.model.*;
import com.egeprep.repo.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class TeacherCabinetService {

    private static final Pattern TOPIC_KEY = Pattern.compile("(5\\.\\d+)");
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TeacherGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final UserRepository userRepository;
    private final SubtopicRepository subtopicRepository;
    private final TaskRepository taskRepository;
    private final TestResultRepository testResultRepository;
    private final VariantService variantService;
    private final ObjectMapper objectMapper;

    public TeacherCabinetService(
            TeacherGroupRepository groupRepository,
            GroupMemberRepository memberRepository,
            AssignmentRepository assignmentRepository,
            AssignmentSubmissionRepository submissionRepository,
            UserRepository userRepository,
            SubtopicRepository subtopicRepository,
            TaskRepository taskRepository,
            TestResultRepository testResultRepository,
            VariantService variantService,
            ObjectMapper objectMapper
    ) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.userRepository = userRepository;
        this.subtopicRepository = subtopicRepository;
        this.taskRepository = taskRepository;
        this.testResultRepository = testResultRepository;
        this.variantService = variantService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public CabinetDtos.OverviewMetrics overview(Long teacherId) {
        List<TeacherGroup> groups = groupRepository.findByTeacherIdOrderByCreatedAtDesc(teacherId);
        int students = groups.stream().mapToInt(g -> (int) memberRepository.countByGroupId(g.getId())).sum();
        int active = 0;
        int completed = 0;
        for (TeacherGroup g : groups) {
            active += (int) assignmentRepository.countByGroupIdAndStatus(g.getId(), AssignmentStatus.ACTIVE);
            completed += (int) assignmentRepository.countByGroupIdAndStatus(g.getId(), AssignmentStatus.COMPLETED);
        }
        return new CabinetDtos.OverviewMetrics(groups.size(), students, active, completed);
    }

    @Transactional(readOnly = true)
    public List<CabinetDtos.GroupSummary> listGroups(Long teacherId) {
        return groupRepository.findByTeacherIdOrderByCreatedAtDesc(teacherId).stream()
                .map(g -> new CabinetDtos.GroupSummary(
                        g.getId(),
                        g.getName(),
                        g.getJoinCode(),
                        (int) memberRepository.countByGroupId(g.getId()),
                        (int) assignmentRepository.countByGroupIdAndStatus(g.getId(), AssignmentStatus.ACTIVE)
                ))
                .toList();
    }

    @Transactional
    public CabinetDtos.GroupSummary createGroup(Long teacherId, String name) {
        User teacher = userRepository.findById(teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        TeacherGroup group = new TeacherGroup();
        group.setTeacher(teacher);
        group.setName(name.trim());
        group.setJoinCode(generateJoinCode());
        groupRepository.save(group);
        return new CabinetDtos.GroupSummary(group.getId(), group.getName(), group.getJoinCode(), 0, 0);
    }

    @Transactional(readOnly = true)
    public CabinetDtos.GroupDetail getGroup(Long teacherId, Long groupId) {
        TeacherGroup group = requireGroup(teacherId, groupId);
        List<CabinetDtos.GroupMemberRow> members = memberRepository.findByGroupIdWithUsers(groupId).stream()
                .map(m -> {
                    Integer pct = latestPercentForUser(m.getUser().getId());
                    return new CabinetDtos.GroupMemberRow(
                            m.getUser().getId(),
                            m.getUser().getDisplayName(),
                            m.getUser().getEmail(),
                            pct
                    );
                })
                .toList();
        return new CabinetDtos.GroupDetail(group.getId(), group.getName(), group.getJoinCode(), members);
    }

    @Transactional(readOnly = true)
    public List<CabinetDtos.AssignmentSummary> listAssignments(Long teacherId, AssignmentStatus status) {
        List<Assignment> list = status == null
                ? assignmentRepository.findByTeacherIdOrderByCreatedAtDesc(teacherId)
                : assignmentRepository.findByTeacherIdAndStatusOrderByCreatedAtDesc(teacherId, status);
        return list.stream().map(this::toAssignmentSummary).toList();
    }

    @Transactional
    public CabinetDtos.AssignmentSummary createAssignment(Long teacherId, CabinetDtos.CreateAssignmentRequest req) {
        TeacherGroup group = requireGroup(teacherId, req.groupId());
        if (req.subtopicIds().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Выберите хотя бы одну подтему");
        }
        for (Long subtopicId : req.subtopicIds()) {
            if (!subtopicRepository.existsById(subtopicId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Подтема не найдена: " + subtopicId);
            }
            if (taskRepository.countBySubtopicId(subtopicId) == 0) {
                Subtopic st = subtopicRepository.findById(subtopicId).orElseThrow();
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Нет заданий в подтеме: " + st.getName());
            }
        }
        User teacher = userRepository.findById(teacherId).orElseThrow();
        Assignment a = new Assignment();
        a.setTeacher(teacher);
        a.setGroup(group);
        a.setTitle(req.title().trim());
        a.setDeadline(req.deadline());
        a.setStatus(AssignmentStatus.ACTIVE);
        a.setSubtopicIds(new ArrayList<>(req.subtopicIds()));
        assignmentRepository.save(a);
        return toAssignmentSummary(a);
    }

    @Transactional
    public CabinetDtos.AssignmentSummary completeAssignment(Long teacherId, Long assignmentId) {
        Assignment a = requireAssignment(teacherId, assignmentId);
        a.setStatus(AssignmentStatus.COMPLETED);
        assignmentRepository.save(a);
        return toAssignmentSummary(a);
    }

    @Transactional(readOnly = true)
    public CabinetDtos.AssignmentStats getAssignmentStats(Long teacherId, Long assignmentId) {
        Assignment a = requireAssignment(teacherId, assignmentId);
        List<AssignmentSubmission> submissions = submissionRepository.findByAssignmentIdWithUsers(assignmentId);
        Map<Long, AssignmentSubmission> byUser = submissions.stream()
                .collect(Collectors.toMap(s -> s.getUser().getId(), s -> s, (x, y) -> x));
        return buildStats(
                a.getGroup(),
                a.getId(),
                a.getTitle(),
                false,
                a.getSubtopicIds(),
                a.getSubtopicIds(),
                byUser,
                submissions,
                null
        );
    }

    @Transactional(readOnly = true)
    public CabinetDtos.AssignmentStats getGroupGeneralStats(Long teacherId, Long groupId) {
        TeacherGroup group = requireGroup(teacherId, groupId);
        List<Assignment> assignments = assignmentRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        LinkedHashSet<Long> allSubtopicIds = new LinkedHashSet<>();
        for (Assignment a : assignments) {
            allSubtopicIds.addAll(a.getSubtopicIds());
        }
        List<AssignmentSubmission> submissions = submissionRepository.findByGroupIdWithUsers(groupId);
        return buildStats(
                group,
                null,
                "Общая статистика",
                true,
                new ArrayList<>(allSubtopicIds),
                new ArrayList<>(allSubtopicIds),
                Map.of(),
                submissions,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<CabinetDtos.StudentGroupSummary> listStudentGroups(Long studentId) {
        return memberRepository.findByUserIdWithGroups(studentId).stream()
                .map(gm -> {
                    TeacherGroup g = gm.getGroup();
                    return new CabinetDtos.StudentGroupSummary(
                            g.getId(),
                            g.getName(),
                            g.getTeacher().getDisplayName(),
                            (int) memberRepository.countByGroupId(g.getId()),
                            (int) assignmentRepository.countByGroupIdAndStatus(g.getId(), AssignmentStatus.ACTIVE)
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public CabinetDtos.StudentGroupDetail getStudentGroup(Long studentId, Long groupId) {
        requireStudentInGroup(studentId, groupId);
        TeacherGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Группа не найдена"));
        List<CabinetDtos.ClassmateRow> classmates = memberRepository.findByGroupIdWithUsers(groupId).stream()
                .map(m -> new CabinetDtos.ClassmateRow(
                        m.getUser().getId(),
                        m.getUser().getDisplayName(),
                        latestPercentForUser(m.getUser().getId())
                ))
                .toList();
        return new CabinetDtos.StudentGroupDetail(
                group.getId(),
                group.getName(),
                group.getTeacher().getDisplayName(),
                classmates.size(),
                classmates
        );
    }

    @Transactional(readOnly = true)
    public CabinetDtos.AssignmentStats getStudentAssignmentStats(Long studentId, Long assignmentId) {
        Assignment a = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Задание не найдено"));
        requireStudentInGroup(studentId, a.getGroup().getId());
        List<AssignmentSubmission> submissions = submissionRepository.findByAssignmentIdWithUsers(assignmentId).stream()
                .filter(s -> s.getUser().getId().equals(studentId))
                .toList();
        Map<Long, AssignmentSubmission> byUser = submissions.stream()
                .collect(Collectors.toMap(s -> s.getUser().getId(), s -> s, (x, y) -> x));
        return buildStats(
                a.getGroup(),
                a.getId(),
                a.getTitle(),
                false,
                a.getSubtopicIds(),
                a.getSubtopicIds(),
                byUser,
                submissions,
                studentId
        );
    }

    @Transactional(readOnly = true)
    public CabinetDtos.AssignmentStats getStudentGeneralStats(Long studentId, Long groupId) {
        requireStudentInGroup(studentId, groupId);
        TeacherGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Группа не найдена"));
        List<Assignment> assignments = assignmentRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        LinkedHashSet<Long> allSubtopicIds = new LinkedHashSet<>();
        for (Assignment a : assignments) {
            allSubtopicIds.addAll(a.getSubtopicIds());
        }
        List<AssignmentSubmission> submissions = submissionRepository.findByGroupIdWithUsers(groupId).stream()
                .filter(s -> s.getUser().getId().equals(studentId))
                .toList();
        return buildStats(
                group,
                null,
                "Общая статистика",
                true,
                new ArrayList<>(allSubtopicIds),
                new ArrayList<>(allSubtopicIds),
                Map.of(),
                submissions,
                studentId
        );
    }

    @Transactional(readOnly = true)
    public CabinetDtos.AssignmentStats getStudentPersonalStats(Long studentId) {
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Map<Long, List<Boolean>> bySubtopic = new HashMap<>();
        LinkedHashSet<Long> allSubtopicIds = new LinkedHashSet<>();
        for (TestResult tr : testResultRepository.findByUserIdOrderByTakenAtDesc(studentId)) {
            for (Map.Entry<Long, Boolean> e : parseSubtopicResults(tr.getSubtopicResultsJson()).entrySet()) {
                allSubtopicIds.add(e.getKey());
                bySubtopic.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
            }
        }
        return buildPersonalStats(student, new ArrayList<>(allSubtopicIds), bySubtopic);
    }

    private CabinetDtos.AssignmentStats buildPersonalStats(
            User student,
            List<Long> subtopicIds,
            Map<Long, List<Boolean>> bySubtopic
    ) {
        Map<Long, Subtopic> subtopicMap = loadSubtopicMap(subtopicIds);
        List<String> topicKeys = buildTopicKeys(subtopicIds, subtopicMap);
        List<CabinetDtos.TopicHeatColumn> columns = topicKeys.stream()
                .map(k -> new CabinetDtos.TopicHeatColumn(k, k))
                .toList();

        Map<String, Integer> topicPercents = topicPercentsFromAggregated(bySubtopic, subtopicIds, subtopicMap);
        List<Integer> rowPercents = topicKeys.stream()
                .map(k -> topicPercents.getOrDefault(k, null))
                .toList();
        Integer overall = overallPercentFromAggregated(bySubtopic);
        boolean completed = overall != null;

        List<List<List<CabinetDtos.SubtopicStatItem>>> subtopicCells = new ArrayList<>();
        List<List<CabinetDtos.SubtopicStatItem>> rowCells = new ArrayList<>();
        for (String topicKey : topicKeys) {
            rowCells.add(subtopicStatsForTopicAggregated(topicKey, subtopicIds, subtopicMap, bySubtopic));
        }
        subtopicCells.add(rowCells);

        List<CabinetDtos.StudentStatsRow> students = List.of(new CabinetDtos.StudentStatsRow(
                student.getId(),
                student.getDisplayName(),
                completed,
                overall,
                rowPercents.stream().map(p -> p != null ? p : -1).toList()
        ));

        List<List<String>> heatMap = List.of(rowPercents.stream()
                .map(p -> p == null ? "x" : p >= 80 ? "g" : p >= 50 ? "a" : "r")
                .toList());

        int avg = overall != null ? overall : 0;

        return new CabinetDtos.AssignmentStats(
                null,
                "Личная статистика",
                "Самостоятельная тренировка",
                null,
                false,
                1,
                completed ? 1 : 0,
                avg,
                students,
                columns,
                heatMap,
                subtopicCells
        );
    }

    private void requireStudentInGroup(Long studentId, Long groupId) {
        if (!memberRepository.existsByGroupIdAndUserId(groupId, studentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к группе");
        }
    }

    private CabinetDtos.AssignmentStats buildStats(
            TeacherGroup group,
            Long assignmentId,
            String title,
            boolean generalStats,
            List<Long> columnSubtopicIds,
            List<Long> drilldownSubtopicIds,
            Map<Long, AssignmentSubmission> submissionByUser,
            List<AssignmentSubmission> allSubmissions,
            Long onlyUserId
    ) {
        int memberCount = onlyUserId != null ? 1 : (int) memberRepository.countByGroupId(group.getId());
        Map<Long, Subtopic> subtopicMap = loadSubtopicMap(columnSubtopicIds);
        List<String> topicKeys = buildTopicKeys(columnSubtopicIds, subtopicMap);
        List<CabinetDtos.TopicHeatColumn> columns = topicKeys.stream()
                .map(k -> new CabinetDtos.TopicHeatColumn(k, k))
                .toList();

        Map<Long, Map<Long, List<Boolean>>> generalResultsByUser = generalStats
                ? buildGeneralResultsByUser(allSubmissions)
                : Map.of();

        List<CabinetDtos.StudentStatsRow> students = new ArrayList<>();
        List<List<String>> heatMap = new ArrayList<>();
        List<List<List<CabinetDtos.SubtopicStatItem>>> subtopicCells = new ArrayList<>();

        for (GroupMember gm : memberRepository.findByGroupIdWithUsers(group.getId())) {
            User u = gm.getUser();
            if (onlyUserId != null && !u.getId().equals(onlyUserId)) {
                continue;
            }
            AssignmentSubmission sub = generalStats ? null : submissionByUser.get(u.getId());
            Map<Long, List<Boolean>> userGeneral = generalResultsByUser.getOrDefault(u.getId(), Map.of());

            Map<String, Integer> topicPercents = generalStats
                    ? topicPercentsFromAggregated(userGeneral, drilldownSubtopicIds, subtopicMap)
                    : (sub != null
                            ? topicPercentsFromSubmission(sub, drilldownSubtopicIds)
                            : Map.of());

            List<Integer> rowPercents = topicKeys.stream()
                    .map(k -> topicPercents.getOrDefault(k, null))
                    .toList();

            boolean completed = generalStats
                    ? userGeneral.values().stream().anyMatch(list -> !list.isEmpty())
                    : sub != null;

            Integer overall = generalStats
                    ? overallPercentFromAggregated(userGeneral)
                    : (sub != null && sub.getTotalCount() > 0
                            ? Math.round(100f * sub.getCorrectCount() / sub.getTotalCount())
                            : null);

            List<List<CabinetDtos.SubtopicStatItem>> studentCells = new ArrayList<>();
            for (String topicKey : topicKeys) {
                List<CabinetDtos.SubtopicStatItem> cellItems = generalStats
                        ? subtopicStatsForTopicAggregated(topicKey, drilldownSubtopicIds, subtopicMap, userGeneral)
                        : subtopicStatsForTopicAssignment(topicKey, drilldownSubtopicIds, subtopicMap, sub);
                studentCells.add(cellItems);
            }

            students.add(new CabinetDtos.StudentStatsRow(
                    u.getId(),
                    u.getDisplayName(),
                    completed,
                    overall,
                    rowPercents.stream().map(p -> p != null ? p : -1).toList()
            ));
            heatMap.add(rowPercents.stream()
                    .map(p -> p == null ? "x" : p >= 80 ? "g" : p >= 50 ? "a" : "r")
                    .toList());
            subtopicCells.add(studentCells);
        }

        int completedCount = generalStats
                ? (int) students.stream().filter(CabinetDtos.StudentStatsRow::completed).count()
                : (onlyUserId != null ? (int) students.stream().filter(CabinetDtos.StudentStatsRow::completed).count() : allSubmissions.size());

        int avg = (int) students.stream()
                .filter(CabinetDtos.StudentStatsRow::completed)
                .map(CabinetDtos.StudentStatsRow::percent)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);

        return new CabinetDtos.AssignmentStats(
                assignmentId,
                title,
                group.getName(),
                group.getId(),
                generalStats,
                memberCount,
                completedCount,
                avg,
                students,
                columns,
                heatMap,
                subtopicCells
        );
    }

    private Map<Long, Subtopic> loadSubtopicMap(List<Long> subtopicIds) {
        if (subtopicIds.isEmpty()) {
            return Map.of();
        }
        return subtopicRepository.findAllById(subtopicIds).stream()
                .collect(Collectors.toMap(Subtopic::getId, s -> s, (a, b) -> a, LinkedHashMap::new));
    }

    private List<String> buildTopicKeys(List<Long> subtopicIds, Map<Long, Subtopic> subtopicMap) {
        LinkedHashMap<String, String> keys = new LinkedHashMap<>();
        subtopicIds.stream()
                .map(subtopicMap::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(st -> topicKey(st.getTopic().getName())))
                .forEach(st -> keys.putIfAbsent(topicKey(st.getTopic().getName()), topicKey(st.getTopic().getName())));
        return new ArrayList<>(keys.keySet());
    }

    private Map<Long, Map<Long, List<Boolean>>> buildGeneralResultsByUser(List<AssignmentSubmission> submissions) {
        Map<Long, Map<Long, List<Boolean>>> out = new HashMap<>();
        for (AssignmentSubmission sub : submissions) {
            Long userId = sub.getUser().getId();
            Map<Long, Boolean> parsed = parseSubtopicResults(sub.getSubtopicResultsJson());
            Map<Long, List<Boolean>> userMap = out.computeIfAbsent(userId, id -> new HashMap<>());
            for (Long subtopicId : sub.getAssignment().getSubtopicIds()) {
                userMap.computeIfAbsent(subtopicId, id -> new ArrayList<>())
                        .add(parsed.getOrDefault(subtopicId, false));
            }
        }
        return out;
    }

    private Integer overallPercentFromAggregated(Map<Long, List<Boolean>> bySubtopic) {
        int correct = 0;
        int total = 0;
        for (List<Boolean> vals : bySubtopic.values()) {
            for (Boolean ok : vals) {
                total++;
                if (Boolean.TRUE.equals(ok)) {
                    correct++;
                }
            }
        }
        return total > 0 ? Math.round(100f * correct / total) : null;
    }

    private Map<String, Integer> topicPercentsFromAggregated(
            Map<Long, List<Boolean>> bySubtopic,
            List<Long> subtopicIds,
            Map<Long, Subtopic> subtopicMap
    ) {
        Map<String, List<Boolean>> byTopic = new LinkedHashMap<>();
        for (Long subtopicId : subtopicIds) {
            Subtopic st = subtopicMap.get(subtopicId);
            if (st == null) continue;
            String key = topicKey(st.getTopic().getName());
            List<Boolean> vals = bySubtopic.get(subtopicId);
            if (vals == null || vals.isEmpty()) continue;
            byTopic.computeIfAbsent(key, k -> new ArrayList<>()).addAll(vals);
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        byTopic.forEach((k, vals) -> {
            if (vals.isEmpty()) return;
            int pct = Math.round(100f * vals.stream().filter(Boolean::booleanValue).count() / vals.size());
            out.put(k, pct);
        });
        return out;
    }

    private List<CabinetDtos.SubtopicStatItem> subtopicStatsForTopicAssignment(
            String columnTopicKey,
            List<Long> assignmentSubtopicIds,
            Map<Long, Subtopic> subtopicMap,
            AssignmentSubmission sub
    ) {
        Map<Long, Boolean> results = sub != null ? parseSubtopicResults(sub.getSubtopicResultsJson()) : Map.of();
        List<CabinetDtos.SubtopicStatItem> items = new ArrayList<>();
        for (Long subtopicId : assignmentSubtopicIds) {
            Subtopic st = subtopicMap.get(subtopicId);
            if (st == null || !columnTopicKey.equals(topicKey(st.getTopic().getName()))) {
                continue;
            }
            boolean attempted = sub != null;
            boolean correct = attempted && Boolean.TRUE.equals(results.get(subtopicId));
            int percent = attempted ? (correct ? 100 : 0) : -1;
            items.add(new CabinetDtos.SubtopicStatItem(
                    subtopicId,
                    st.getName(),
                    attempted,
                    correct ? 1 : 0,
                    attempted ? 1 : 0,
                    percent
            ));
        }
        return items;
    }

    private List<CabinetDtos.SubtopicStatItem> subtopicStatsForTopicAggregated(
            String columnTopicKey,
            List<Long> scopeSubtopicIds,
            Map<Long, Subtopic> subtopicMap,
            Map<Long, List<Boolean>> bySubtopic
    ) {
        List<CabinetDtos.SubtopicStatItem> items = new ArrayList<>();
        for (Long subtopicId : scopeSubtopicIds) {
            Subtopic st = subtopicMap.get(subtopicId);
            if (st == null || !columnTopicKey.equals(topicKey(st.getTopic().getName()))) {
                continue;
            }
            List<Boolean> vals = bySubtopic.getOrDefault(subtopicId, List.of());
            boolean attempted = !vals.isEmpty();
            int correctCount = (int) vals.stream().filter(Boolean::booleanValue).count();
            int totalCount = vals.size();
            int percent = attempted ? Math.round(100f * correctCount / totalCount) : -1;
            items.add(new CabinetDtos.SubtopicStatItem(
                    subtopicId,
                    st.getName(),
                    attempted,
                    correctCount,
                    totalCount,
                    percent
            ));
        }
        return items;
    }

    @Transactional
    public void joinGroup(Long studentId, String joinCode) {
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (student.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "В группу могут вступать только ученики");
        }
        TeacherGroup group = groupRepository.findByJoinCodeIgnoreCase(joinCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Группа с таким кодом не найдена"));
        if (memberRepository.existsByGroupIdAndUserId(group.getId(), studentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Вы уже в этой группе");
        }
        GroupMember m = new GroupMember();
        m.setGroup(group);
        m.setUser(student);
        memberRepository.save(m);
    }

    @Transactional(readOnly = true)
    public List<CabinetDtos.StudentAssignmentRow> listStudentAssignments(Long studentId) {
        return assignmentRepository.findAllForStudent(studentId).stream()
                .map(a -> {
                    Optional<AssignmentSubmission> sub = submissionRepository.findByAssignmentIdAndUserId(a.getId(), studentId);
                    Integer pct = sub.map(s -> s.getTotalCount() > 0
                            ? Math.round(100f * s.getCorrectCount() / s.getTotalCount()) : null).orElse(null);
                    return new CabinetDtos.StudentAssignmentRow(
                            a.getId(),
                            a.getTitle(),
                            a.getGroup().getName(),
                            a.getDeadline(),
                            a.getStatus(),
                            a.getSubtopicIds().size(),
                            sub.isPresent(),
                            pct
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskDtos.VariantBuildResponse buildAssignmentVariant(Long studentId, Long assignmentId) {
        Assignment a = requireAssignmentForStudent(studentId, assignmentId);
        if (submissionRepository.findByAssignmentIdAndUserId(assignmentId, studentId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Задание уже выполнено");
        }
        return buildFromSubtopics(a.getSubtopicIds());
    }

    @Transactional
    public TaskDtos.VariantSubmitResponse submitAssignment(Long studentId, Long assignmentId, TaskDtos.VariantSubmitRequest req) {
        Assignment a = requireAssignmentForStudent(studentId, assignmentId);
        if (submissionRepository.findByAssignmentIdAndUserId(assignmentId, studentId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Задание уже выполнено");
        }
        TaskDtos.VariantSubmitResponse result = variantService.submit(req);
        List<CabinetDtos.SubtopicResultItem> subtopicResults = new ArrayList<>();
        Map<Long, Boolean> resultByTask = result.results().stream()
                .collect(Collectors.toMap(TaskDtos.VariantResultItem::taskId, TaskDtos.VariantResultItem::correct));
        for (Long subtopicId : a.getSubtopicIds()) {
            List<Task> tasks = taskRepository.findBySubtopicIdIn(List.of(subtopicId));
            boolean ok = tasks.stream().anyMatch(t -> Boolean.TRUE.equals(resultByTask.get(t.getId())));
            subtopicResults.add(new CabinetDtos.SubtopicResultItem(subtopicId, ok));
        }
        try {
            User student = userRepository.findById(studentId).orElseThrow();
            AssignmentSubmission sub = new AssignmentSubmission();
            sub.setAssignment(a);
            sub.setUser(student);
            sub.setCorrectCount(result.correctCount());
            sub.setTotalCount(result.total());
            sub.setSubtopicResultsJson(objectMapper.writeValueAsString(subtopicResults));
            submissionRepository.save(sub);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Не удалось сохранить результат");
        }
        return result;
    }

    private TaskDtos.VariantBuildResponse buildFromSubtopics(List<Long> subtopicIds) {
        List<Task> picked = new ArrayList<>();
        for (Long subtopicId : subtopicIds) {
            List<Task> pool = taskRepository.findBySubtopicIdIn(List.of(subtopicId));
            if (pool.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Нет заданий в подтеме " + subtopicId);
            }
            Collections.shuffle(pool);
            picked.add(pool.get(0));
        }
        Collections.shuffle(picked);
        return new TaskDtos.VariantBuildResponse(picked.stream().map(variantService::toPublicTask).toList());
    }

    private Assignment requireAssignmentForStudent(Long studentId, Long assignmentId) {
        Assignment a = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Задание не найдено"));
        if (a.getStatus() != AssignmentStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Задание завершено");
        }
        if (!memberRepository.existsByGroupIdAndUserId(a.getGroup().getId(), studentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к заданию");
        }
        if (a.getDeadline() != null && a.getDeadline().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Срок выполнения истёк");
        }
        return a;
    }

    private TeacherGroup requireGroup(Long teacherId, Long groupId) {
        return groupRepository.findByIdAndTeacherId(groupId, teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Группа не найдена"));
    }

    private Assignment requireAssignment(Long teacherId, Long assignmentId) {
        return assignmentRepository.findByIdAndTeacherId(assignmentId, teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Задание не найдено"));
    }

    private CabinetDtos.AssignmentSummary toAssignmentSummary(Assignment a) {
        int members = (int) memberRepository.countByGroupId(a.getGroup().getId());
        int done = (int) submissionRepository.countByAssignmentId(a.getId());
        return new CabinetDtos.AssignmentSummary(
                a.getId(),
                a.getTitle(),
                a.getGroup().getName(),
                a.getGroup().getId(),
                a.getDeadline(),
                a.getStatus(),
                a.getSubtopicIds().size(),
                done,
                members
        );
    }

    private Integer latestPercentForUser(Long userId) {
        return submissionRepository.findFirstByUserIdOrderByTakenAtDesc(userId)
                .map(s -> s.getTotalCount() > 0
                        ? Math.round(100f * s.getCorrectCount() / s.getTotalCount())
                        : null)
                .orElse(null);
    }

    private Map<String, Integer> topicPercentsFromSubmission(AssignmentSubmission sub, List<Long> subtopicIds) {
        Map<Long, Boolean> bySubtopic = parseSubtopicResults(sub.getSubtopicResultsJson());
        Map<String, List<Boolean>> byTopic = new LinkedHashMap<>();
        for (Long subtopicId : subtopicIds) {
            subtopicRepository.findById(subtopicId).ifPresent(st -> {
                String key = topicKey(st.getTopic().getName());
                byTopic.computeIfAbsent(key, k -> new ArrayList<>())
                        .add(bySubtopic.getOrDefault(subtopicId, false));
            });
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        byTopic.forEach((k, vals) -> {
            if (vals.isEmpty()) return;
            int pct = Math.round(100f * vals.stream().filter(Boolean::booleanValue).count() / vals.size());
            out.put(k, pct);
        });
        return out;
    }

    private Map<Long, Boolean> parseSubtopicResults(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            List<CabinetDtos.SubtopicResultItem> items = objectMapper.readValue(json, new TypeReference<>() {});
            return items.stream().collect(Collectors.toMap(CabinetDtos.SubtopicResultItem::subtopicId, CabinetDtos.SubtopicResultItem::correct));
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String topicKey(String topicName) {
        Matcher m = TOPIC_KEY.matcher(topicName);
        return m.find() ? m.group(1) : topicName;
    }

    private static String generateJoinCode() {
        StringBuilder sb = new StringBuilder(5);
        for (int i = 0; i < 5; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
