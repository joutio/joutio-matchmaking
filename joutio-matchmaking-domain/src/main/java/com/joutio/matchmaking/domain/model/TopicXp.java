package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** L'XP cumulée d'un joueur dans le sujet de la salle : elle règle la difficulté des questions. */
public record TopicXp(int value) implements ValueObject {

    public TopicXp {
        if (value < 0) {
            throw new MatchmakingValueProblems.NegativeTopicXpProblem(value);
        }
    }
}
