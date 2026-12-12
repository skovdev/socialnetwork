package local.socialnetwork.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.ClassFileImporter;

import com.tngtech.archunit.lang.ArchRule;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.ArrayList;

import java.util.function.Function;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import static org.junit.jupiter.api.Assertions.fail;

/**
 * Documents and enforces the intended module boundaries between features
 * (auth, profiles, posts, comments, likes) and infrastructure packages (core, shared).
 * <p>
 * Repositories are checked with a dependency rule: any use of another feature's repository fails,
 * including calls to inherited {@code CrudRepository} methods such as {@code findById}. Use the
 * owning feature's service instead.
 * <p>
 * Layers follow controller -&gt; service -&gt; repository: controllers never touch repositories or entities
 * (they work with DTOs), and lower layers never depend on higher ones. Other features call a feature's
 * service interfaces, never its {@code service.impl} classes.
 * <p>
 * Entities are checked with {@code onlyBeAccessed()}, which is looser on purpose: features hold JPA
 * associations to each other's entities (e.g. {@code Comment.post}). It only catches calls to members
 * declared directly on the entity, not inherited ones such as {@code getId()} from {@code AbstractBaseModel}.
 */
class ModuleBoundaryTest {

    private static final String BASE_PACKAGE = "local.socialnetwork";
    private static final String[] FEATURES = {"auth", "profiles", "posts", "comments", "likes", "follows"};

    private static JavaClasses importProductionClasses() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE_PACKAGE);
    }

    @Test
    void featuresDoNotUseOtherFeaturesRepositories() {
        JavaClasses classes = importProductionClasses();
        checkPerFeature(classes, feature -> noClasses()
                .that().resideOutsideOfPackage(BASE_PACKAGE + "." + feature + "..")
                .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + "." + feature + ".repository.."));
    }

    @Test
    void featuresDoNotAccessOtherFeaturesEntitiesDirectly() {
        JavaClasses classes = importProductionClasses();
        checkPerFeature(classes, feature -> classes()
                .that().resideInAPackage(BASE_PACKAGE + "." + feature + ".entity..")
                .should().onlyBeAccessed().byAnyPackage(BASE_PACKAGE + "." + feature + ".."));
    }

    @Test
    void controllersDoNotDependOnRepositories() {
        ArchRule rule = noClasses()
                .that().resideInAPackage(BASE_PACKAGE + "..controller..")
                .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + "..repository..");

        rule.check(importProductionClasses());
    }

    @Test
    void controllersDoNotDependOnEntities() {
        ArchRule rule = noClasses()
                .that().resideInAPackage(BASE_PACKAGE + "..controller..")
                .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + "..entity..");

        rule.check(importProductionClasses());
    }

    @Test
    void featuresDoNotDependOnOtherFeaturesServiceImplementations() {
        JavaClasses classes = importProductionClasses();
        checkPerFeature(classes, feature -> noClasses()
                .that().resideOutsideOfPackage(BASE_PACKAGE + "." + feature + "..")
                .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + "." + feature + ".service.impl.."));
    }

    @Test
    void servicesAndRepositoriesDoNotDependOnControllers() {
        ArchRule rule = noClasses()
                .that().resideInAnyPackage(BASE_PACKAGE + "..service..", BASE_PACKAGE + "..repository..")
                .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + "..controller..");

        rule.check(importProductionClasses());
    }

    @Test
    void repositoriesDoNotDependOnServices() {
        ArchRule rule = noClasses()
                .that().resideInAPackage(BASE_PACKAGE + "..repository..")
                .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + "..service..");

        rule.check(importProductionClasses());
    }

    @Test
    void coreAndSharedDoNotDependOnFeaturePackages() {
        JavaClasses classes = importProductionClasses();

        ArchRule rule = noClasses()
                .that().resideInAnyPackage(BASE_PACKAGE + ".core..", BASE_PACKAGE + ".shared..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        BASE_PACKAGE + ".auth..",
                        BASE_PACKAGE + ".profiles..",
                        BASE_PACKAGE + ".posts..",
                        BASE_PACKAGE + ".comments..",
                        BASE_PACKAGE + ".likes..",
                        BASE_PACKAGE + ".follows..");

        rule.check(classes);
    }

    private static void checkPerFeature(JavaClasses classes, Function<String, ArchRule> ruleForFeature) {
        List<String> violations = new ArrayList<>();
        for (String feature : FEATURES) {
            try {
                ruleForFeature.apply(feature).check(classes);
            } catch (AssertionError e) {
                violations.add("Feature [" + feature + "]:" + System.lineSeparator() + e.getMessage());
            }
        }
        if (!violations.isEmpty()) {
            fail(String.join(System.lineSeparator() + System.lineSeparator(), violations));
        }
    }
}
