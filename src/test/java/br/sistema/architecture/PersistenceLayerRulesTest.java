package br.sistema.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class PersistenceLayerRulesTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().importPackages("br.sistema");
    }

    @Test
    void jpaEntitiesMustResideInInfrastructureEntityPackage() {
        var rule = noClasses()
                .that().areAnnotatedWith(Entity.class)
                .should().resideOutsideOfPackage("..infrastructure.persistence.jpa.entity..")
                .because("JPA @Entity classes belong only in infrastructure.persistence.jpa.entity");

        rule.check(classes);
    }
}
