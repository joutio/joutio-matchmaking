package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Un salon qu'un joueur a ouvert et qui attend encore ses joueurs, tel que le côté commande le tient. */
public record OpenRoom(RoomIdentifier roomId, TopicIdentifier topicId, RoomOrigin origin) implements ValueObject {
}
