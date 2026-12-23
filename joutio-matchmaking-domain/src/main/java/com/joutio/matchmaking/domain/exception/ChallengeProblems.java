package com.joutio.matchmaking.domain.exception;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.time.Instant;
import java.util.Map;

/** Problèmes des défis et revanches. */
public interface ChallengeProblems {

    class ChallengeNotFoundProblem extends BaseProblem {
        public ChallengeNotFoundProblem(ChallengeIdentifier challengeId) {
            super("urn:joutio:challenge:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "Challenge not found", "No challenge with id " + challengeId,
                    Map.of("challengeId", challengeId.value()));
        }
    }

    class SelfChallengeProblem extends BaseProblem {
        public SelfChallengeProblem(PlayerIdentifier playerId) {
            super("urn:joutio:challenge:self", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Challenge not possible", "A player cannot challenge themselves",
                    Map.of("playerId", playerId.value()));
        }
    }

    class OpponentDeletedProblem extends BaseProblem {
        public OpponentDeletedProblem(PlayerIdentifier opponentId) {
            super("urn:joutio:challenge:opponentDeleted", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Opponent deleted", "The opponent has deleted their account",
                    Map.of("opponentId", opponentId.value()));
        }
    }

    class OpponentSuspendedProblem extends BaseProblem {
        public OpponentSuspendedProblem(PlayerIdentifier opponentId) {
            super("urn:joutio:challenge:opponentSuspended", ProblemCategory.BUSINESS_CONFLICT,
                    "Opponent suspended", "The opponent is suspended",
                    Map.of("opponentId", opponentId.value()));
        }
    }

    /** La partie d'origine d'une revanche est inconnue. */
    class RematchSourceNotFoundProblem extends BaseProblem {
        public RematchSourceNotFoundProblem(GameIdentifier gameId) {
            super("urn:joutio:game:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "Game not found", "No game with id " + gameId,
                    Map.of("gameId", gameId.value()));
        }
    }

    /** Le lanceur n'a pas joué la partie d'origine de la revanche. */
    class RematchNotAllowedProblem extends BaseProblem {
        public RematchNotAllowedProblem(GameIdentifier gameId, PlayerIdentifier playerId) {
            super("urn:joutio:challenge:rematchNotAllowed", ProblemCategory.PERMISSION,
                    "Rematch not allowed", "The player did not play the source game",
                    Map.of("gameId", gameId.value(), "playerId", playerId.value()));
        }
    }

    /** Partie d'origine contre le bot, ou adversaire qui n'y jouait pas. */
    class InvalidRematchProblem extends BaseProblem {
        public InvalidRematchProblem(GameIdentifier gameId, String detail) {
            super("urn:joutio:challenge:invalidRematch", ProblemCategory.VALIDATION,
                    "Invalid rematch", detail,
                    Map.of("gameId", gameId.value()));
        }
    }

    /** Un défi est déjà en attente entre les deux joueurs sur ce sujet, dans un sens ou dans l'autre. */
    class ChallengeAlreadyPendingProblem extends BaseProblem {
        public ChallengeAlreadyPendingProblem(PlayerIdentifier opponentId, TopicIdentifier topicId) {
            super("urn:joutio:challenge:alreadyPending", ProblemCategory.BUSINESS_CONFLICT,
                    "Challenge already pending", "A challenge is already pending with this player on this topic",
                    Map.of("opponentId", opponentId.value(), "topicId", topicId.value()));
        }
    }

    /**
     * Plafond de défis envoyés en attente du plan ({@code DuelPlan}) : {@code limit} celui du joueur, {@code
     * premiumLimit} celui de Premium (égaux : Premium ne le monte pas).
     */
    class ChallengeQuotaExceededProblem extends BaseProblem {
        public ChallengeQuotaExceededProblem(int limit, int premiumLimit) {
            super("urn:joutio:challenge:quotaExceeded", ProblemCategory.BUSINESS_QUOTA_EXCEEDED,
                    "Challenge quota exceeded", "The player has reached the maximum number of pending challenges",
                    Map.of("limit", limit, "premiumLimit", premiumLimit));
        }
    }

    /** Seul l'adversaire répond, seul le lanceur relance ou annule. */
    class ChallengeNotAllowedProblem extends BaseProblem {
        public ChallengeNotAllowedProblem(ChallengeIdentifier challengeId, PlayerIdentifier playerId) {
            super("urn:joutio:challenge:notAllowed", ProblemCategory.PERMISSION,
                    "Challenge action not allowed", "The player " + playerId + " cannot do this on this challenge",
                    Map.of("challengeId", challengeId.value(), "playerId", playerId.value()));
        }
    }

    /** Répondre à un défi qui n'est plus en attente. */
    class ChallengeNotPendingProblem extends BaseProblem {
        public ChallengeNotPendingProblem(ChallengeIdentifier challengeId, ChallengeStatus status) {
            super("urn:joutio:challenge:notPending", ProblemCategory.BUSINESS_CONFLICT,
                    "Challenge settled", "This challenge is no longer pending (" + status + ")",
                    Map.of("challengeId", challengeId.value(), "status", status.name()));
        }
    }

    /** Cadence des relances ({@code ChallengeRules}) : prochaine relance à {@code remindableAt}. */
    class ChallengeReminderCooldownProblem extends BaseProblem {
        public ChallengeReminderCooldownProblem(ChallengeIdentifier challengeId, Instant remindableAt) {
            super("urn:joutio:challenge:reminderCooldown", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Reminder too soon", "Next reminder possible at " + remindableAt,
                    Map.of("challengeId", challengeId.value(), "remindableAt", remindableAt.toString()));
        }
    }
}
