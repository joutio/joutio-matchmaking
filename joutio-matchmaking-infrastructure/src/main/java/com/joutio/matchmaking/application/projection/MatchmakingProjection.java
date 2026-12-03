package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.exception.MatchmakingExceptions;
import com.joutio.matchmaking.domain.model.Matchmaking;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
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
 * Read model des tickets d'appariement, qui sert aussi d'index au pool ({@code status = SEARCHING}, sans ligne dans
 * {@code matchmaking_claim}) : chaque {@link MatchmakingEvent} s'applique au ticket ({@link Matchmaking#apply}), qui est
 * enregistré (supprimé à sa purge), puis l'événement est émis aux abonnés de {@link GetMatchmakingQuery} au commit.
 */
@Component
@ProcessingGroup("matchmaking-projection")
public class MatchmakingProjection {

    private final MatchmakingRepositoryPort tickets;
    private final QueryUpdateEmitter emitter;

    public MatchmakingProjection(MatchmakingRepositoryPort tickets, QueryUpdateEmitter emitter) {
        this.tickets = tickets;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(MatchmakingEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        if (event instanceof MatchmakingEvent.MatchmakingPurgedEvent) {
            tickets.deleteById(event.matchmakingId());
        } else {
            tickets.save(event instanceof MatchmakingEvent.MatchmakingStartedEvent started
                    ? Matchmaking.started(started, sequence)
                    : tickets.findById(event.matchmakingId())
                            .orElseThrow(() -> new MatchmakingExceptions.MatchmakingNotFoundProblem(
                                    event.matchmakingId()))
                            .apply(event, sequence));
        }
        emitter.emit(GetMatchmakingQuery.class, query -> query.matchmakingId().equals(event.matchmakingId()),
                EventEnvelope.of(event.matchmakingId(), sequence, at, event));
    }
}
