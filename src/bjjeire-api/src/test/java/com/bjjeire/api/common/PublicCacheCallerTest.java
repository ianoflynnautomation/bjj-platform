package com.bjjeire.api.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Only public listings may call {@link ApiCache#getOrCreate} (#9151). A class that caches a sign-up, an order, stock or
 * an account fails here.
 */
@Tag("#9151")
class PublicCacheCallerTest {
    /** Research R5: the upcoming list, a published page, results and the leaderboard, suggestions, the catalogue. */
    private static final Set<String> ALLOWED = Set.of(
            "CompetitionServiceImpl",
            "ResultServiceImpl",
            "AcademySuggestionServiceImpl",
            "ProductServiceImpl",
            "MembershipPlanServiceImpl",
            "TimetableServiceImpl");

    @Test
    void shouldLetOnlyPublicListingsLoadThroughTheCache() throws Exception {
        Path classes = classesDirectory();
        List<String> callers = new ArrayList<>();
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path classFile :
                    files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String fileName = classFile.getFileName().toString();
                if (fileName.contains("$") || "package-info.class".equals(fileName)) {
                    continue;
                }
                String simpleName = fileName.substring(0, fileName.length() - ".class".length());
                if ("ApiCache".equals(simpleName) || ALLOWED.contains(simpleName)) {
                    continue;
                }
                String utf8 = new String(Files.readAllBytes(classFile), StandardCharsets.ISO_8859_1);
                if (utf8.contains("getOrCreate")) {
                    callers.add(simpleName);
                }
            }
        }
        assertThat(callers).isEmpty();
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
