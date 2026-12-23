package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;

/** Les salons qu'un joueur a ouverts et qui attendent leurs joueurs : un salon partagé par sujet, et les quotas. */
public record OpenRooms(List<OpenRoom> values) implements ValueObject {

    public OpenRooms {
        values = List.copyOf(values);
    }

    /** Un seul salon partagé par sujet, dans le quota du plan. */
    public void requireSharedRoomAllowed(TopicIdentifier topicId, DuelPlan plan) {
        List<OpenRoom> shared = of(RoomOrigin.SHARED);
        for (OpenRoom room : shared) {
            if (room.topicId().equals(topicId)) {
                throw new RoomProblems.RoomAlreadyOpenOnTopicProblem(room.roomId(), topicId);
            }
        }
        if (shared.size() >= plan.sharedRooms()) {
            throw new RoomProblems.RoomQuotaExceededProblem(plan.sharedRooms(), DuelPlan.PREMIUM.sharedRooms());
        }
    }

    /** Seuls les salons bot comptent dans leur quota : un salon partagé sur le même sujet n'empêche pas l'entraînement. */
    public void requireBotRoomAllowed(DuelPlan plan) {
        if (of(RoomOrigin.BOT).size() >= plan.botRooms()) {
            throw new RoomProblems.RoomQuotaExceededProblem(plan.botRooms(), DuelPlan.PREMIUM.botRooms());
        }
    }

    private List<OpenRoom> of(RoomOrigin origin) {
        return values.stream().filter(room -> room.origin() == origin).toList();
    }
}
