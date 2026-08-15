package br.sistema.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class SecurityLayerRulesTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.sistema");
    }

    @Test
    void applicationMustNotDependOnSecurityImplementations() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("br.sistema.security..")
                .because("application uses security ports only, not crypto implementations");

        rule.check(classes);
    }

    @Test
    void domainMustNotDependOnSecurity() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAPackage("br.sistema.security..")
                .because("domain must remain independent of security adapters");

        rule.check(classes);
    }

    @Test
    void securityMustNotDependOnPresentation() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..security..")
                .should().dependOnClassesThat().resideInAPackage("..presentation..")
                .because("security adapters must not depend on presentation");

        rule.check(classes);
    }
}
