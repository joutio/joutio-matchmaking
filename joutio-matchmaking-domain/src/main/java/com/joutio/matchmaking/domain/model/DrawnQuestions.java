package com.joutio.matchmaking.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.util.List;

/**
 * Les questions tirées pour une partie, dans l'ordre des manches. Le tirage peut en rendre moins que
 * {@link RoomRules#QUESTIONS_PER_GAME} quand le sujet manque de questions dans les langues des joueurs : la salle échoue
 * alors ({@link #enough()}).
 */
public record DrawnQuestions(List<QuestionSnapshot> values) implements ValueObject {

    public DrawnQuestions {
        values = List.copyOf(values);
    }

    public boolean enough() {
        return values.size() >= RoomRules.QUESTIONS_PER_GAME;
    }

    public int count() {
        return values.size();
    }
}
