package com.joutio.matchmaking.domain.model;

import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.ddd.types.ValueObject;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * La couverture linguistique d'un sujet, calculée sur les questions recopiées de theme au lancement d'une recherche et
 * portée par {@code MatchmakingStartedEvent} : la saga compare localement, sans requête bloquante, et le rejeu reste
 * déterministe.
 */
public record TopicLanguageCoverage(List<LanguageCoverage> combinations) implements ValueObject {

    /** Le nombre de questions approuvées dans toutes les langues de {@code languages}. */
    public record LanguageCoverage(Set<Language> languages, int approvedCount) implements ValueObject {

        public LanguageCoverage {
            languages = Set.copyOf(languages);
        }
    }

    public TopicLanguageCoverage {
        combinations = List.copyOf(combinations);
    }

    public static TopicLanguageCoverage empty() {
        return new TopicLanguageCoverage(List.of());
    }

    /**
     * La couverture des questions approuvées d'un sujet, chacune par ses langues : pour chaque jeu de langues non
     * vide, le nombre de questions écrites dans toutes ces langues.
     */
    public static TopicLanguageCoverage of(List<Set<Language>> approvedQuestionLanguages) {
        Language[] languages = Language.values();
        List<LanguageCoverage> combinations = new ArrayList<>();
        for (int mask = 1; mask < (1 << languages.length); mask++) {
            Set<Language> combination = EnumSet.noneOf(Language.class);
            for (int index = 0; index < languages.length; index++) {
                if ((mask & (1 << index)) != 0) {
                    combination.add(languages[index]);
                }
            }
            int count = 0;
            for (Set<Language> questionLanguages : approvedQuestionLanguages) {
                if (questionLanguages.containsAll(combination)) {
                    count++;
                }
            }
            combinations.add(new LanguageCoverage(combination, count));
        }
        return new TopicLanguageCoverage(combinations);
    }

    public int approvedCountFor(Set<Language> languages) {
        for (LanguageCoverage coverage : combinations) {
            if (coverage.languages().equals(languages)) {
                return coverage.approvedCount();
            }
        }
        return 0;
    }
}
