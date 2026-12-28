package com.custiva.hub;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** The DDD rules from day one. A failure here means the design drifted, not that the test is wrong. */
@AnalyzeClasses(packagesOf = HubApplication.class, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

	private static final String ROOT = HubApplication.class.getPackageName() + ".";

	@ArchTest
	static final ArchRule domainIsPlainJava = classes().that()
		.resideInAPackage("..domain..")
		.should()
		.onlyDependOnClassesThat()
		.resideInAnyPackage("java..", "..domain..");

	@ArchTest
	static final ArchRule applicationKnowsNoAdapters = noClasses().that()
		.resideInAPackage("..application..")
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage("..infrastructure..", "..web..", "jakarta.persistence..", "java.sql..");

	@ArchTest
	static final ArchRule webKnowsNoInfrastructure = noClasses().that()
		.resideInAPackage("..hub.*.web..")
		.should()
		.dependOnClassesThat()
		.resideInAPackage("..hub.*.infrastructure..");

	@ArchTest
	static final ArchRule infrastructureKnowsNoWeb = noClasses().that()
		.resideInAPackage("..hub.*.infrastructure..")
		.should()
		.dependOnClassesThat()
		.resideInAPackage("..hub.*.web..");

	@ArchTest
	static final ArchRule modulesHaveNoCycles = slices().matching("com.custiva.hub.(*)..").should().beFreeOfCycles();

	@ArchTest
	static final ArchRule modulesUseOnlyEachOthersRootPackage = classes()
		.that(DescribedPredicate.describe("belong to a module", type -> !module(type).isEmpty()))
		.should(new ArchCondition<>("use only the root package of other modules") {
			@Override
			public void check(JavaClass type, ConditionEvents events) {
				for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
					String target = module(dependency.getTargetClass());
					boolean internal = !target.isEmpty() && !target.equals("shared") && !target.equals(module(type))
							&& !dependency.getTargetClass().getPackageName().equals(ROOT + target);
					if (internal) {
						events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
					}
				}
			}
		});

	private static String module(JavaClass type) {
		String name = type.getPackageName();
		return name.startsWith(ROOT) ? name.substring(ROOT.length()).split("\\.")[0] : "";
	}

}
