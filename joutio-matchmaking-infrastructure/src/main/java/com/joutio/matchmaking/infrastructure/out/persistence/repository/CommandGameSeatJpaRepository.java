package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandGameSeatJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandGameSeatJpaRepository extends JpaRepository<CommandGameSeatJpaEntity, String> {

    void deleteByPlayer1IdOrPlayer2Id(String player1Id, String player2Id);
}
