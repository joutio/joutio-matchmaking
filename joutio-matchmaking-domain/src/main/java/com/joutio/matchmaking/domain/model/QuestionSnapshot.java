package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Une question de theme, figée au tirage : ses contenus par langue, son image, sa difficulté et sa bonne réponse. La
 * salle la transmet telle quelle à la partie.
 */
public record QuestionSnapshot(
        QuestionIdentifier questionId,
        QuestionContents translations,
        @Nullable MediaUrl imageUrl,
        @Nullable QuestionDifficulty difficulty,
        Choice correctAnswer
) implements ValueObject {
}
