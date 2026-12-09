package com.joutio.matchmaking.domain.model;

import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Set;

/**
 * La couverture linguistique d'un sujet, préparée par le BFF (theme) au lancement d'une recherche et portée par
 * {@code MatchmakingStartedEvent} : la saga compare localement, sans requête bloquante, et le rejeu reste déterministe.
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

    public int approvedCountFor(Set<Language> languages) {
        for (LanguageCoverage coverage : combinations) {
            if (coverage.languages().equals(languages)) {
                return coverage.approvedCount();
            }
        }
        return 0;
    }
}
