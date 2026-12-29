package com.nuntius;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ModuleBoundariesTest {

    private static final String BASE = "com.nuntius";

    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "auth", Set.of(),
            "notification", Set.of("template", "preference", "auth"),
            "template", Set.of(),
            "preference", Set.of(),
            "routing", Set.of(),
            "delivery", Set.of("notification", "channel", "template", "routing"),
            "outbox", Set.of("routing"),
            "channel", Set.of(),
            "ai", Set.of(),
            "platform", Set.of());

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages(BASE);
    }

    @Test
    void modulesDependOnlyOnTheirAllowedModules() {
        for (Map.Entry<String, Set<String>> entry : ALLOWED.entrySet()) {
            String module = entry.getKey();
            List<String> forbidden = ALLOWED.keySet().stream()
                    .filter(other -> !other.equals(module)
                            && !other.equals("platform")
                            && !entry.getValue().contains(other))
                    .map(other -> BASE + "." + other + "..")
                    .toList();
            noClasses().that().resideInAPackage(BASE + "." + module + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(forbidden.toArray(String[]::new))
                    .as("Module '" + module + "' must only depend on its allowed modules")
                    .allowEmptyShould(true)
                    .check(classes);
        }
    }

    @Test
    void repositoriesAreOnlyUsedInsideTheirOwnModule() {
        for (String module : ALLOWED.keySet()) {
            String modulePackage = BASE + "." + module + "..";
            noClasses().that().resideOutsideOfPackage(modulePackage)
                    .should().dependOnClassesThat(
                            JavaClass.Predicates.resideInAPackage(modulePackage)
                                    .and(JavaClass.Predicates.simpleNameEndingWith("Repository")))
                    .as("Repositories of module '" + module + "' must not be used from other modules")
                    .check(classes);
        }
    }

    @Test
    void channelModuleKnowsNothingOfKafka() {
        noClasses().that().resideInAPackage(BASE + ".channel..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework.kafka..", "org.apache.kafka..")
                .allowEmptyShould(true)
                .check(classes);
    }
}