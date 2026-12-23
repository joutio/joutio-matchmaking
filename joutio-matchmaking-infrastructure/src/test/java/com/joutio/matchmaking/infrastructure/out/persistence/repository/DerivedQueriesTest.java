package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.GenericTypeResolver;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.parser.PartTree;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.stream.Stream;

/**
 * Chaque méthode des repositories, hors requête déclarée ({@code @Query}), est une requête dérivée de son nom : son chemin de propriétés doit exister sur
 * l'entité, ce que Spring Data ne vérifierait qu'au démarrage.
 */
class DerivedQueriesTest {

    static Stream<Method> methods() {
        return Stream.of(RoomJpaRepository.class, RoomParticipantJpaRepository.class, MatchmakingJpaRepository.class,
                        MatchmakingClaimJpaRepository.class, ChallengeJpaRepository.class,
                        CommandBlockJpaRepository.class, CommandPlayerTopicXpJpaRepository.class,
                        CommandTopicQuestionJpaRepository.class, CommandGameSeatJpaRepository.class,
                        CommandOpenChallengeJpaRepository.class, CommandOpenRoomJpaRepository.class)
                .flatMap(repository -> Arrays.stream(repository.getDeclaredMethods()))
                .filter(method -> !method.isAnnotationPresent(Query.class));
    }

    @ParameterizedTest
    @MethodSource("methods")
    void resolvesOnItsEntity(Method method) {
        Class<?> entity = GenericTypeResolver.resolveTypeArguments(method.getDeclaringClass(), Repository.class)[0];

        new PartTree(method.getName(), entity);
    }
}
