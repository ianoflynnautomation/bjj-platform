package com.bjjeire.api.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.mongo.MongoLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * One copy runs each scheduled job (ShedLock, #9150). The lock documents live in {@code shedLock}. Feature code never
 * reads that collection. {@code lockAtLeastFor} stays at zero, so a finished job can run again immediately. Each method
 * sets {@code lockAtMostFor} above its worst run.
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
public class SchedulerLockConfig {
    @Bean
    LockProvider lockProvider(MongoTemplate mongoTemplate) {
        return new MongoLockProvider(mongoTemplate.getDb());
    }
}
