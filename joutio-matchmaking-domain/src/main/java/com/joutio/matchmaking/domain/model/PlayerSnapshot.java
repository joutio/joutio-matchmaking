package com.joutio.matchmaking.domain.model;

import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Un joueur tel que la salle le lit côté commande à son entrée (profil et langue de player, XP du sujet et Elo de
 * progression), porté par {@code RoomEnteredEvent} : la préparation ne relit rien. Sa langue règle le tirage, son XP
 * du sujet la difficulté, son Elo est figé dans la partie.
 *
 * @param rating {@code null} tant que le joueur n'a pas d'Elo
 */
public record PlayerSnapshot(
        PlayerName name,
        Language language,
        TopicXp topicXp,
        @Nullable Rating rating
) implements ValueObject {
}
