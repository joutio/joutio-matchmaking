package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery.GetMatchmakingQuery;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/**
 * Les recherches servies, qui font aussi le pool ({@code SEARCHING}) : chaque {@link MatchmakingEvent} s'applique à la
 * recherche ({@link Matchmaking#apply}), qui est enregistrée (supprimée à sa purge), puis poussée entière aux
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
                   @SequenceNumber long sequence) {
        save(Matchmaking.started(event, sequence));
    }

    @EventHandler
    @Transactional
    public void on(MatchmakingEvent.MatchmakingPurgedEvent event) {
        matchmakings.deleteById(event.matchmakingId());
    }

    @EventHandler
    @Transactional
    public void on(MatchmakingEvent event, @SequenceNumber long sequence) {
        Matchmaking matchmaking = matchmakings.findById(event.matchmakingId())
                .orElseThrow(() -> new MatchmakingProblems.MatchmakingNotFoundProblem(event.matchmakingId()));
        save(matchmaking.apply(event, sequence));
    }

    private void save(Matchmaking matchmaking) {
        matchmakings.save(matchmaking);
        emitter.emit(GetMatchmakingQuery.class,
                query -> query.matchmakingId().equals(matchmaking.matchmakingId()),
                matchmaking);
    }
}
