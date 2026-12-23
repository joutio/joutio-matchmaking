package com.joutio.matchmaking;

import com.joutio.axon.test.JoutioArchitectureRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Règles d'architecture communes (ADR 0004). */
@AnalyzeClasses(packages = "com.joutio.matchmaking", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule architecture = JoutioArchitectureRules.all();

    /** Les tables {@code cmd_*} ne servent que les règles des agrégats : aucune lecture servie ne les voit. */
    @ArchTest
    static final ArchRule commandSideTablesStayOnTheCommandSide = noClasses()
            .that().haveSimpleNameNotStartingWith("DuelFacts")
            .and().haveSimpleNameNotStartingWith("Command")
            .should().dependOnClassesThat().haveNameMatching(
                    "com\\.joutio\\.matchmaking\\.infrastructure\\.out\\.persistence\\..*\\.Command.*")
            .because("les tables côté commande ne sont lues que par les @AggregatePort et écrites par leurs projecteurs");
}
