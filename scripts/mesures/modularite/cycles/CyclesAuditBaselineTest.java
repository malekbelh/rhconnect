package com.rhconnect.measurement;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CyclesAuditBaselineTest {

    private static final String PACKAGE_PREFIX = "com.rhconnect.";

    @Test
    void measuresCyclesBetweenDirectPackages() {
        JavaClasses classes = new ClassFileImporter().importPath(Paths.get("target/classes"));
        Set<String> directPackages = new TreeSet<>();
        List<String> projectClasses = new ArrayList<>();

        for (var javaClass : classes) {
            String packageName = javaClass.getPackageName();
            if (packageName.startsWith(PACKAGE_PREFIX)) {
                String directPackage = packageName.substring(PACKAGE_PREFIX.length()).split("\\.")[0];
                directPackages.add(directPackage);
                projectClasses.add(javaClass.getName());
            }
        }

        assertEquals(13, directPackages.size(), "The measurement scope must contain the 13 contract packages.");
        assertFalse(projectClasses.isEmpty(), "No compiled com.rhconnect classes were imported.");

        EvaluationResult result = slices()
                .matching("com.rhconnect.(*)..")
                .should()
                .beFreeOfCycles()
                .evaluate(classes);
        List<String> cycleDetails = result.getFailureReport().getDetails();

        System.out.printf("CYCLES_PACKAGES=%d%n", directPackages.size());
        System.out.printf("CYCLES_CLASSES=%d%n", projectClasses.size());
        System.out.printf("CYCLES_RESULT=%s%n", result.hasViolation() ? "FAIL" : "PASS");
        System.out.printf("CYCLES_FINDINGS=%d%n", cycleDetails.size());
        for (String detail : cycleDetails) {
            System.out.println("CYCLE_DETAIL=" + detail.replaceAll("\\s+", " ").trim());
        }
    }
}
