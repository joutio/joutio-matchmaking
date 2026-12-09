package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery.GetMatchmakingQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Les recherches servies, qui font aussi le pool ({@code SEARCHING}) : chaque {@link MatchmakingEvent} s'applique à la
 * recherche ({@link Matchmaking#apply}), qui est enregistrée (supprimée à sa purge), puis l'événement est poussé aux
 * abonnés de {@link GetMatchmakingQuery} au commit.
 */
@Component
@ProcessingGroup("matchmaking-projection")
public class MatchmakingProjection {

    private final MatchmakingRepositoryPort matchmakings;
    private final QueryUpdateEmitter emitter;

    public MatchmakingProjection(MatchmakingRepositoryPort matchmakings, QueryUpdateEmitter emitter) {
        this.matchmakings = matchmakings;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(MatchmakingEvent.MatchmakingStartedEvent event,
                   @SequenceNumber long sequence,
                   @Timestamp Instant at) {
        matchmakings.save(Matchmaking.started(event, sequence));
        emit(event, sequence, at);
    }

    @EventHandler
    @Transactional
    public void on(MatchmakingEvent.MatchmakingPurgedEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        matchmakings.deleteById(event.matchmakingId());
        emit(event, sequence, at);
    }

    @EventHandler
    @Transactional
    public void on(MatchmakingEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        Matchmaking matchmaking = matchmakings.findById(event.matchmakingId())
                .orElseThrow(() -> new MatchmakingProblems.MatchmakingNotFoundProblem(event.matchmakingId()));
        matchmakings.save(matchmaking.apply(event, sequence));
        emit(event, sequence, at);
    }

    private void emit(MatchmakingEvent event, long sequence, Instant at) {
        EventEnvelope envelope = EventEnvelope.of(event.matchmakingId().value(), sequence, at, event);
        emitter.emit(GetMatchmakingQuery.class,
                query -> query.matchmakingId().equals(event.matchmakingId()),
                envelope);
    }
}
