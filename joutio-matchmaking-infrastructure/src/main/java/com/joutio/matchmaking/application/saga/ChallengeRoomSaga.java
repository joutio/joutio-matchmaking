package com.joutio.matchmaking.application.saga;

import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import lombok.Getter;
import lombok.Setter;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.spring.stereotype.Saga;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Ouvre le salon d'un défi accepté : deux agrégats, le défi et le salon, que la saga relie. Elle nomme le salon,
 * demande sa création, puis, à l'accusé {@code RoomCreatedEvent}, le fait enregistrer par le défi ; sans accusé à
 * l'échéance, le défi échoue. Le joueur n'apprend donc jamais un salon avant qu'il existe.
 */
@Saga
@ProcessingGroup("challenge-room-saga")
public class ChallengeRoomSaga {

    private static final Logger logger = LoggerFactory.getLogger(ChallengeRoomSaga.class);

    @Autowired
    private transient CommandGateway commandGateway;

    @Autowired
    private transient DeadlineManager deadlineManager;

    @Getter
    @Setter
    private ChallengeIdentifier challengeId;

    @Getter
    @Setter
    private String roomCreationDeadlineId;

    @StartSaga
    @SagaEventHandler(associationProperty = "challengeId")
    public void on(ChallengeEvent.ChallengeAcceptedEvent event) {
        this.challengeId = event.challengeId();
        RoomIdentifier roomId = roomOf(challengeId);
        SagaLifecycle.associateWith("roomId", roomId.value());
        this.roomCreationDeadlineId = deadlineManager.schedule(
                Deadline.CHALLENGE_ROOM_CREATION_TIMEOUT,
                Deadline.CHALLENGE_ROOM_CREATION);
        logger.info("Création du salon de défi demandée: challengeId={}, roomId={}", challengeId, roomId);
        commandGateway.send(new RoomCommand.CreateChallengeRoomCommand(
                roomId,
                event.topicId(),
                event.challengerId(),
                event.opponentId(),
                event.sourceGameId()));
    }

    /** Le salon existe : le défi l'enregistre. */
    @EndSaga
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomCreatedEvent event) {
        deadlineManager.cancelSchedule(Deadline.CHALLENGE_ROOM_CREATION, roomCreationDeadlineId);
        commandGateway.send(new ChallengeCommand.OpenChallengeRoomCommand(challengeId, event.roomId()));
    }

    @EndSaga
    @DeadlineHandler(deadlineName = Deadline.CHALLENGE_ROOM_CREATION)
    public void onRoomCreationTimeout() {
        logger.info("Salon de défi non créé à temps: challengeId={}", challengeId);
        commandGateway.send(new ChallengeCommand.FailChallengeCommand(challengeId));
    }

    /**
     * Un défi ouvre au plus un salon, dont l'identifiant dérive du défi : une création rejouée vise le même salon au lieu
     * d'en ouvrir un second. Le préfixe évite la collision d'identifiant avec l'agrégat {@code Challenge} dans le même
     * event store.
     */
    private static RoomIdentifier roomOf(ChallengeIdentifier challengeId) {
        return new RoomIdentifier("room-" + challengeId.value());
    }
}
