package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * FR-018, ADR-0033: only the Stripe adapter in {@code billing} imports {@code com.stripe} for gym money. Competitions,
 * merch and Connect keep the Stripe code they had before spec 010. Any other importer fails this test, so a feature
 * that "just creates a PaymentIntent" is caught in {@code java_api}.
 */
class ProcessorBoundaryTest {
    private static final Path MAIN = Path.of("src/main/java/com/bjjeire/api");

    /** Packages that used Stripe before spec 010 (ADR-0013, ADR-0016, ADR-0025). */
    private static final Set<String> PRE_GYM_PACKAGES = Set.of("common", "order", "registration", "organisation");

    private static final String ADAPTER = "billing/StripeProcessor.java";

    @Test
    void shouldImportStripeOnlyInTheAdapterAndThePreGymPackages() {
        List<String> offenders = stripeImporters().stream()
                .filter(path -> !ADAPTER.equals(path))
                .filter(path -> !PRE_GYM_PACKAGES.contains(path.substring(0, path.indexOf('/'))))
                .toList();

        assertThat(offenders)
                .as("classes outside the Stripe adapter that import com.stripe")
                .isEmpty();
        assertThat(stripeImporters()).as("the adapter is where the boundary is").contains(ADAPTER);
    }

    private static List<String> stripeImporters() {
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(path -> path.toString().endsWith(".java"))
                    .filter(ProcessorBoundaryTest::importsStripe)
                    .map(path -> MAIN.relativize(path).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    private static boolean importsStripe(Path file) {
        try (Stream<String> lines = Files.lines(file)) {
            return lines.map(String::strip).anyMatch(line -> line.startsWith("import com.stripe."));
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
