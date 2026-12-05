package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Every scheduled job takes a ShedLock lock with a bounded hold (#9150). A new {@code @Scheduled} method fails here
 * until it names its {@code lockAtMostFor}.
 */
@Tag("#9150")
class ScheduledWorkLockTest {
    private static final String LOCK = "net.javacrumbs.shedlock.spring.annotation.SchedulerLock";

    @Test
    void shouldLockEveryScheduledMethodForABoundedTime() throws Exception {
        List<String> problems = new ArrayList<>();
        Path classes = classesDirectory();
        try (Stream<Path> files = Files.walk(classes)) {
            List<Path> classFiles = files.filter(path -> path.toString().endsWith(".class"))
                    .sorted()
                    .toList();
            for (Path classFile : classFiles) {
                String binaryName = classes.relativize(classFile)
                        .toString()
                        .replace('\\', '/')
                        .replace('/', '.')
                        .replaceAll("\\.class$", "");
                if (!binaryName.startsWith("com.bjjeire.api.") || binaryName.contains("$")) {
                    continue;
                }
                Class<?> type = Class.forName(binaryName, false, ScheduledWorkLockTest.class.getClassLoader());
                for (Method method : type.getDeclaredMethods()) {
                    if (method.getAnnotation(Scheduled.class) == null) {
                        continue;
                    }
                    String atMost = lockAtMostFor(method);
                    if (atMost == null) {
                        problems.add(type.getSimpleName() + "." + method.getName() + " has no @SchedulerLock");
                    } else if (atMost.isBlank() || !atMost.startsWith("P")) {
                        problems.add(type.getSimpleName() + "." + method.getName()
                                + " lockAtMostFor must be an ISO-8601 duration");
                    }
                }
            }
        }
        assertThat(problems).isEmpty();
    }

    private static String lockAtMostFor(Method method) throws ReflectiveOperationException {
        for (Annotation annotation : method.getDeclaredAnnotations()) {
            if (LOCK.equals(annotation.annotationType().getName())) {
                return (String)
                        annotation.annotationType().getMethod("lockAtMostFor").invoke(annotation);
            }
        }
        return null;
    }

    private static Path classesDirectory() {
        Path module = Path.of("target", "classes");
        if (Files.isDirectory(module)) {
            return module;
        }
        Path fromRoot = Path.of("src", "bjjeire-api", "target", "classes");
        if (Files.isDirectory(fromRoot)) {
            return fromRoot;
        }
        throw new IllegalStateException(
                "Compiled classes not found from " + Path.of("").toAbsolutePath());
    }
}
