package com.egeprep.config;

import com.egeprep.model.Subject;
import com.egeprep.repo.SubjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;

@Configuration
public class ObshchestvoznaniePravoSeed {

    private static final String SUBJECT_SLUG = "obshchestvoznanie-pravo";

    @Bean
    @Order(100)
    ApplicationRunner seedObshchestvoznaniePravo(SubjectRepository subjectRepository, ObjectMapper objectMapper) {
        return args -> {
            if (subjectRepository.findBySlug(SUBJECT_SLUG).isPresent()) {
                return;
            }
            ClassPathResource resource = new ClassPathResource("seed/obshchestvoznanie-pravo.json");
            JsonNode root = objectMapper.readTree(resource.getInputStream());
            Subject subject = ObshchestvoznaniePravoSeedHelper.buildSubject(root, subjectRepository.count(), objectMapper);
            subjectRepository.save(subject);
        };
    }

    @Bean
    @Order(101)
    ApplicationRunner backfillObshchestvoznaniePravoTasks(ObshchestvoznaniePravoTaskBackfill backfill) {
        return args -> backfill.run();
    }
}
