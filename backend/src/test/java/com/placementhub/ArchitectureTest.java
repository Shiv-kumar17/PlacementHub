package com.placementhub;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * Enforces the modular-monolith boundaries from docs/ARCHITECTURE.md §1 and §4.
 * A failing rule here means a module reached into another module's internals.
 */
@AnalyzeClasses(packages = "com.placementhub", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "com.placementhub.";

    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..")
            .because("controllers go through services (business logic + authorization)");

    @ArchTest
    static final ArchRule domainDoesNotDependOnWebLayer = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..controller..", "..dto..")
            .because("entities must not know about the HTTP layer");

    @ArchTest
    static final ArchRule modulesDoNotTouchOtherModulesRepositories = classes()
            .that().resideInAPackage("com.placementhub..")
            .should(notAccessRepositoriesOfOtherModules());

    private static ArchCondition<JavaClass> notAccessRepositoriesOfOtherModules() {
        return new ArchCondition<>("not access repositories of other modules") {
            @Override
            public void check(JavaClass source, ConditionEvents events) {
                String sourceModule = moduleOf(source);
                for (Dependency dependency : source.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    boolean isRepository = target.getPackageName().contains(".repository");
                    if (isRepository && target.getPackageName().startsWith(ROOT)
                            && !moduleOf(target).equals(sourceModule)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static String moduleOf(JavaClass javaClass) {
        String pkg = javaClass.getPackageName();
        if (!pkg.startsWith(ROOT)) {
            return pkg;
        }
        String rest = pkg.substring(ROOT.length());
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }
}
