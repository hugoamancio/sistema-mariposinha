package br.sistema.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class PresentationLayerRulesTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().importPackages("br.sistema");
    }

    @Test
    void presentationMustNotDependOnInfrastructure() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..presentation..")
                .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .because("presentation must not depend on infrastructure directly");

        rule.check(classes);
    }

    @Test
    void presentationMustNotDependOnSecurityImplementations() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..presentation..")
                .should().dependOnClassesThat().resideInAPackage("..security..")
                .because("presentation must use application ports, not security implementations");

        rule.check(classes);
    }

    @Test
    void domainAndApplicationMustNotDependOnJavafx() {
        ArchRule rule = noClasses()
                .that().resideInAnyPackage("..domain..", "..application..")
                .should().dependOnClassesThat().resideInAPackage("javafx..")
                .because("domain and application must remain UI-free");

        rule.check(classes);
    }

    @Test
    void onlyPresentationAppMayDependOnConfig() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..presentation..")
                .and().resideOutsideOfPackage("..presentation.app..")
                .should().dependOnClassesThat().resideInAPackage("..config..")
                .because("only presentation.app may bootstrap AppContext");

        rule.check(classes);
    }
}
