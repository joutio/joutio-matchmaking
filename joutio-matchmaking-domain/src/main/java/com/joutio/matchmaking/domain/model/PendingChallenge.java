package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Un défi en attente, tel que le côté commande le tient. */
public record PendingChallenge(ChallengeIdentifier challengeId,
                               PlayerIdentifier challengerId,
                               PlayerIdentifier opponentId,
                               TopicIdentifier topicId) implements ValueObject {

    /** Il oppose ces deux joueurs, dans un sens ou dans l'autre, sur ce sujet. */
    public boolean opposes(PlayerIdentifier one, PlayerIdentifier other, TopicIdentifier topic) {
        boolean pair = (challengerId.equals(one) && opponentId.equals(other))
                || (challengerId.equals(other) && opponentId.equals(one));
        return pair && topicId.equals(topic);
    }
}
