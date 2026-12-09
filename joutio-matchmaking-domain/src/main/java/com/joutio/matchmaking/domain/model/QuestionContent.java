package com.joutio.matchmaking.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Contenu localisé d'une question tirée : énoncé, réponses A-D et description de l'image ({@code null} si absente). */
public record QuestionContent(
        QuestionText text,
        QuestionAnswers answers,
        @Nullable ImageAlt imageAlt
) implements ValueObject {
}
