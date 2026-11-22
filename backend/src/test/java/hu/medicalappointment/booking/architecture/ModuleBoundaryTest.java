package hu.medicalappointment.booking.architecture;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
class ModuleBoundaryTest{@Test void domainModulesDoNotDependOnSpring(){JavaClasses classes=new ClassFileImporter().importPackages("hu.medicalappointment.booking");noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat().resideInAPackage("org.springframework..").check(classes);}}