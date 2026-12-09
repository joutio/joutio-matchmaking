package com.joutio.matchmaking.domain.exception;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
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

    /** Personne n'entre tant que l'invité n'a pas accepté le défi. */
    class RoomInvitationPendingProblem extends RoomProblem {
        public RoomInvitationPendingProblem(RoomIdentifier roomId) {
            super(roomId, "urn:joutio:room:invitationPending",
                    "Défi en attente", "L'invité n'a pas encore accepté ce défi");
        }
    }

    /** Accepter ou refuser une invitation qui n'est plus en attente. */
    class RoomNotInvitationProblem extends RoomProblem {
        public RoomNotInvitationProblem(RoomIdentifier roomId, RoomStatus status) {
            super(roomId, "urn:joutio:room:notInvitation", ProblemCategory.BUSINESS_AGGREGATE,
                    "Défi résolu", "Ce défi n'est plus en attente (" + status + ")",
                    Map.of("status", status.name()));
        }
    }

    class RoomSelfInvitationProblem extends RoomProblem {
        public RoomSelfInvitationProblem(RoomIdentifier roomId) {
            super(roomId, "urn:joutio:room:selfInvitation",
                    "Défi impossible", "Un joueur ne peut pas se défier lui-même");
        }
    }

    /** L'invité ne correspond pas à l'origine : un défi nomme son invité, un salon partagé n'en nomme pas. */
    class RoomInvalidInvitationProblem extends RoomProblem {
        public RoomInvalidInvitationProblem(RoomIdentifier roomId, RoomOrigin origin) {
            super(roomId, "urn:joutio:room:invalidInvitation", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Invité incohérent", "L'invité de la salle ne correspond pas à son origine (" + origin + ")",
                    Map.of("origin", origin.name()));
        }
    }

    /** Seul le lanceur relance son invitation ; en salle, seul un joueur présent appelle l'autre. */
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

    /** Cadence des relances ({@code RoomRules}) : prochaine relance à {@code remindableAt}. */
    class RoomReminderCooldownProblem extends RoomProblem {
        public RoomReminderCooldownProblem(RoomIdentifier roomId, Instant remindableAt) {
            super(roomId, "urn:joutio:room:reminderCooldown", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Relance trop rapide", "Prochaine relance possible à " + remindableAt,
                    Map.of("remindableAt", remindableAt.toString()));
        }
    }
}
