package com.egeprep.config;

import com.egeprep.model.*;
import com.egeprep.repo.SubjectRepository;
import com.egeprep.repo.UserRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    @Order(0)
    ApplicationRunner seed(
            UserRepository userRepository,
            SubjectRepository subjectRepository,
            PasswordEncoder passwordEncoder
    ) {
        return args -> {
            ensureDefaultAdmin(userRepository, passwordEncoder);
            ensureDefaultTeacher(userRepository, passwordEncoder);
            ensureDefaultStudent(userRepository, passwordEncoder);

            if (subjectRepository.count() > 0) {
                return;
            }

            Subject math = new Subject();
            math.setName("Математика");
            math.setSlug("math");
            math.setSortOrder(0);

            Topic algebra = new Topic();
            algebra.setSubject(math);
            algebra.setName("Алгебра");
            algebra.setSlug("algebra");
            algebra.setSortOrder(0);
            math.getTopics().add(algebra);

            Subtopic derivatives = new Subtopic();
            derivatives.setTopic(algebra);
            derivatives.setName("Производная и экстремумы");
            derivatives.setSortOrder(0);
            algebra.getSubtopics().add(derivatives);

            Task mc = new Task();
            mc.setSubtopic(derivatives);
            mc.setType(TaskType.MULTIPLE_CHOICE);
            mc.setQuestionText("Найдите производную функции f(x) = x³ при x = 1.");
            mc.setCorrectOptionIndex(2);
            mc.setExplanation("Производная 3x², при x=1 получается 3.");
            derivatives.getTasks().add(mc);

            for (int i = 0; i < 4; i++) {
                TaskOption o = new TaskOption();
                o.setTask(mc);
                o.setOrderIndex(i);
                o.setOptionText(switch (i) { case 0 -> "1"; case 1 -> "2"; case 2 -> "3"; default -> "4"; });
                mc.getOptions().add(o);
            }

            Task tx = new Task();
            tx.setSubtopic(derivatives);
            tx.setType(TaskType.TEXT);
            tx.setQuestionText("Сколько будет 7 + 5? (ответ — число)");
            tx.setCorrectAnswersJson("[\"12\"]");
            tx.setExplanation("7 + 5 = 12");
            derivatives.getTasks().add(tx);

            subjectRepository.save(math);
        };
    }

    private static void ensureDefaultAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        final String adminEmail = "admin@ege.local";
        final String defaultPassword = "admin123";

        userRepository.findByEmailIgnoreCase(adminEmail).ifPresentOrElse(
                admin -> {
                    if (admin.getRole() != Role.ADMIN) {
                        admin.setRole(Role.ADMIN);
                        admin.setPasswordHash(passwordEncoder.encode(defaultPassword));
                        admin.setDisplayName("Администратор");
                        userRepository.save(admin);
                    }
                },
                () -> {
                    User admin = new User();
                    admin.setEmail(adminEmail);
                    admin.setPasswordHash(passwordEncoder.encode(defaultPassword));
                    admin.setDisplayName("Администратор");
                    admin.setRole(Role.ADMIN);
                    userRepository.save(admin);
                }
        );
    }

    private static void ensureDefaultTeacher(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        ensureDemoUser(
                userRepository,
                passwordEncoder,
                "teacher@ege.local",
                "teacher123",
                "Учитель Demo",
                Role.TEACHER
        );
    }

    private static void ensureDefaultStudent(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        ensureDemoUser(
                userRepository,
                passwordEncoder,
                "student@ege.local",
                "student123",
                "Ученик Demo",
                Role.STUDENT
        );
    }

    private static void ensureDemoUser(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            String email,
            String defaultPassword,
            String displayName,
            Role role
    ) {
        userRepository.findByEmailIgnoreCase(email).ifPresentOrElse(
                user -> {
                    if (user.getRole() != role) {
                        user.setRole(role);
                        user.setPasswordHash(passwordEncoder.encode(defaultPassword));
                        user.setDisplayName(displayName);
                        userRepository.save(user);
                    }
                },
                () -> {
                    User user = new User();
                    user.setEmail(email);
                    user.setPasswordHash(passwordEncoder.encode(defaultPassword));
                    user.setDisplayName(displayName);
                    user.setRole(role);
                    userRepository.save(user);
                }
        );
    }
}
