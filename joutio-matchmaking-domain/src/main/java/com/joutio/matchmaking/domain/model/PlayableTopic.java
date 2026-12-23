package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Un sujet tel que le côté commande l'a recopié de theme : publié ou non (inconnu : non publié). */
public record PlayableTopic(TopicIdentifier topicId, boolean published) implements ValueObject {

    /** Seul un sujet publié se joue. */
    public void requirePlayable() {
        if (!published) {
            throw new DuelProblems.TopicUnavailableProblem(topicId);
        }
    }
}
