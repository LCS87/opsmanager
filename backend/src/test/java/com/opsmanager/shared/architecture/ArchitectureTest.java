package com.opsmanager.shared.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.springframework.data.repository.Repository;
import org.springframework.web.bind.annotation.RestController;

/**
 * Regras de dependência da arquitetura (docs/02-arquitetura.md, seção 2.3). Qualquer violação
 * quebra o build.
 */
@AnalyzeClasses(packages = "com.opsmanager", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String[] MODULES = {
        "auth", "users", "organizations", "assets", "serviceorders", "dashboards", "audit"
    };

    // R1: dominio nao conhece camadas externas nem frameworks
    @ArchTest
    static final ArchRule dominioNaoDependeDeCamadasExternas =
            noClasses()
                    .that()
                    .resideInAPackage("..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "..application..",
                            "..infrastructure..",
                            "..presentation..",
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.validation..",
                            "com.fasterxml.jackson..",
                            "io.swagger..")
                    .allowEmptyShould(true);

    // R2: aplicacao nao conhece infraestrutura, apresentacao nem web/servlet
    @ArchTest
    static final ArchRule aplicacaoNaoDependeDeInfraestruturaOuApresentacao =
            noClasses()
                    .that()
                    .resideInAPackage("..application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "..infrastructure..",
                            "..presentation..",
                            "org.springframework.web..",
                            "jakarta.servlet..",
                            "jakarta.persistence..",
                            "com.fasterxml.jackson..")
                    .allowEmptyShould(true);

    // R3: apresentacao nao acessa infraestrutura nem dominio diretamente
    @ArchTest
    static final ArchRule apresentacaoNaoDependeDeInfraestruturaOuDominio =
            noClasses()
                    .that()
                    .resideInAPackage("..presentation..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage("..infrastructure..", "..domain..")
                    .allowEmptyShould(true);

    // R4 (por modulo): um modulo so importa de outro o que esta em application.port
    @ArchTest
    static final ArchRule authNaoAcessaInternalsDeOutrosModulos = apenasPortasEntreModulos("auth");

    @ArchTest
    static final ArchRule usersNaoAcessaInternalsDeOutrosModulos =
            apenasPortasEntreModulos("users");

    @ArchTest
    static final ArchRule organizationsNaoAcessaInternalsDeOutrosModulos =
            apenasPortasEntreModulos("organizations");

    @ArchTest
    static final ArchRule assetsNaoAcessaInternalsDeOutrosModulos =
            apenasPortasEntreModulos("assets");

    @ArchTest
    static final ArchRule serviceordersNaoAcessaInternalsDeOutrosModulos =
            apenasPortasEntreModulos("serviceorders");

    @ArchTest
    static final ArchRule dashboardsNaoAcessaInternalsDeOutrosModulos =
            apenasPortasEntreModulos("dashboards");

    @ArchTest
    static final ArchRule auditNaoAcessaInternalsDeOutrosModulos =
            apenasPortasEntreModulos("audit");

    // R5: shared nao depende de nenhum modulo de negocio
    @ArchTest
    static final ArchRule sharedNaoDependeDeModulos =
            noClasses()
                    .that()
                    .resideInAPackage("com.opsmanager.shared..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.opsmanager.auth..",
                            "com.opsmanager.users..",
                            "com.opsmanager.organizations..",
                            "com.opsmanager.assets..",
                            "com.opsmanager.serviceorders..",
                            "com.opsmanager.dashboards..",
                            "com.opsmanager.audit..")
                    .allowEmptyShould(true);

    // R6: entidades JPA so existem na infraestrutura de persistencia
    @ArchTest
    static final ArchRule entidadesJpaApenasNaInfraestruturaDePersistencia =
            classes()
                    .that()
                    .areAnnotatedWith(Entity.class)
                    .should()
                    .resideInAPackage("..infrastructure.persistence..")
                    .allowEmptyShould(true);

    // R7: controllers nao usam repositorios Spring Data diretamente
    @ArchTest
    static final ArchRule controllersNaoDependemDeRepositoriosSpringData =
            noClasses()
                    .that()
                    .areAnnotatedWith(RestController.class)
                    .should()
                    .dependOnClassesThat()
                    .areAssignableTo(Repository.class)
                    .allowEmptyShould(true);

    private static ArchRule apenasPortasEntreModulos(String module) {
        DescribedPredicate<JavaClass> internalsDeOutroModulo =
                new DescribedPredicate<>(
                        "classes internas de outro módulo (fora de application.port)") {
                    @Override
                    public boolean test(JavaClass target) {
                        String pkg = target.getPackageName();
                        for (String other : MODULES) {
                            if (other.equals(module)) {
                                continue;
                            }
                            String otherBase = "com.opsmanager." + other;
                            if (pkg.startsWith(otherBase)
                                    && !pkg.startsWith(otherBase + ".application.port")) {
                                return true;
                            }
                        }
                        return false;
                    }
                };
        return noClasses()
                .that()
                .resideInAPackage("com.opsmanager." + module + "..")
                .should()
                .dependOnClassesThat(internalsDeOutroModulo)
                .allowEmptyShould(true);
    }
}
