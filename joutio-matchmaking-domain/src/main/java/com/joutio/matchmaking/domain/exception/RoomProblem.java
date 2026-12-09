package com.joutio.matchmaking.domain.exception;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.HashMap;
import java.util.Map;

/** Un problème d'une salle : son contexte porte {@code roomId}. */
public abstract class RoomProblem extends BaseProblem {

    protected RoomProblem(RoomIdentifier roomId,
                          String type,
                          ProblemCategory category,
                          String title,
                          String detail,
                          Map<String, Object> context) {
        super(type, category, title, detail, withRoom(context, roomId));
    }

    protected RoomProblem(RoomIdentifier roomId, String type, String title, String detail) {
        this(roomId, type, ProblemCategory.BUSINESS_INVALID_COMMAND, title, detail, Map.of());
    }

    private static Map<String, Object> withRoom(Map<String, Object> context, RoomIdentifier roomId) {
        Map<String, Object> merged = new HashMap<>(context);
        merged.put("roomId", roomId.value());
        return merged;
    }
}
