package com.joutio.matchmaking.domain.exception;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.time.Instant;
import java.util.Map;

/** Problèmes des salles. */
public interface RoomProblems {

    class RoomNotFoundProblem extends RoomProblem {
        public RoomNotFoundProblem(RoomIdentifier roomId) {
            super(roomId, "urn:joutio:room:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "Salle introuvable", "La salle " + roomId + " n'existe pas", Map.of());
        }
    }

    class RoomAlreadyFullProblem extends RoomProblem {
        public RoomAlreadyFullProblem(RoomIdentifier roomId) {
            super(roomId, "urn:joutio:room:alreadyFull",
                    "Salle complète", "Cette salle a déjà un second participant");
        }
    }

    class PlayerNotInRoomProblem extends RoomProblem {
        public PlayerNotInRoomProblem(RoomIdentifier roomId, PlayerIdentifier playerId) {
            super(roomId, "urn:joutio:room:playerNotInRoom", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Joueur absent", "Le joueur " + playerId + " n'est pas dans cette salle",
                    Map.of("playerId", playerId.value()));
        }
    }

    class RoomNotInvitedProblem extends RoomProblem {
        public RoomNotInvitedProblem(RoomIdentifier roomId, PlayerIdentifier playerId) {
            super(roomId, "urn:joutio:room:notInvited", ProblemCategory.PERMISSION,
                    "Salle non adressée", "Le joueur " + playerId + " n'est pas l'invité de cette salle",
                    Map.of("playerId", playerId.value()));
        }
    }

    class ParticipantNotPresentProblem extends RoomProblem {
        public ParticipantNotPresentProblem(RoomIdentifier roomId) {
            super(roomId, "urn:joutio:room:participantNotPresent",
                    "Second participant absent", "Un second participant est requis pour clore la salle");
        }
    }

    /** Seul un joueur présent appelle l'autre. */
    class RoomReminderNotAllowedProblem extends RoomProblem {
        public RoomReminderNotAllowedProblem(RoomIdentifier roomId, PlayerIdentifier playerId) {
            super(roomId, "urn:joutio:room:reminderNotAllowed", ProblemCategory.PERMISSION,
                    "Relance impossible", "Le joueur " + playerId + " ne peut pas relancer cette salle",
                    Map.of("playerId", playerId.value()));
        }
    }

    /** Rien à relancer : salon partagé sans second joueur, adversaire déjà présent, ou entraînement. */
    class RoomReminderUnavailableProblem extends RoomProblem {
        public RoomReminderUnavailableProblem(RoomIdentifier roomId) {
            super(roomId, "urn:joutio:room:reminderUnavailable",
                    "Aucun adversaire à relancer", "Cette salle n'a pas d'adversaire humain absent à relancer");
        }
    }

    /** Cadence des appels ({@code RoomRules}) : prochain appel à {@code remindableAt}. */
    class RoomReminderCooldownProblem extends RoomProblem {
        public RoomReminderCooldownProblem(RoomIdentifier roomId, Instant remindableAt) {
            super(roomId, "urn:joutio:room:reminderCooldown", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Relance trop rapide", "Prochaine relance possible à " + remindableAt,
                    Map.of("remindableAt", remindableAt.toString()));
        }
    }

    /** Un salon partagé attend déjà ses joueurs sur ce sujet ({@code roomId}). */
    class RoomAlreadyOpenOnTopicProblem extends RoomProblem {
        public RoomAlreadyOpenOnTopicProblem(RoomIdentifier roomId, TopicIdentifier topicId) {
            super(roomId, "urn:joutio:room:alreadyOpenOnTopic", ProblemCategory.BUSINESS_CONFLICT,
                    "Room already open on this topic", "A room is already open for this player on this topic",
                    Map.of("topicId", topicId.value()));
        }
    }

    /**
     * Plafond de salons ouverts du plan ({@code DuelPlan}) : {@code limit} celui du joueur, {@code premiumLimit} celui
     * de Premium (égaux : Premium ne le monte pas, comme pour les salons contre le bot).
     */
    class RoomQuotaExceededProblem extends BaseProblem {
        public RoomQuotaExceededProblem(int limit, int premiumLimit) {
            super("urn:joutio:room:quotaExceeded", ProblemCategory.BUSINESS_QUOTA_EXCEEDED,
                    "Room quota exceeded", "The player has reached the maximum number of open rooms",
                    Map.of("limit", limit, "premiumLimit", premiumLimit));
        }
    }
}
