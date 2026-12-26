package com.rhconnect.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Règles d'architecture vérifiées à chaque build (job « Tests unitaires » de la CI).
 * Même règle que la mesure des cycles de la phase 2 (scripts/mesures/modularite/cycles) :
 * aucun cycle entre les packages directs de com.rhconnect.
 * En v0, un cycle audit -> service -> audit existait : audit appelait service.util.CurrentUserService.
 */
@AnalyzeClasses(packages = "com.rhconnect", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule aucun_cycle_entre_packages = slices()
            .matching("com.rhconnect.(*)..")
            .should().beFreeOfCycles();
}
