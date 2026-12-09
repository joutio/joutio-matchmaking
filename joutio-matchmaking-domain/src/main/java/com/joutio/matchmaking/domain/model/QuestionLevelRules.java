package com.joutio.matchmaking.domain.model;

import org.jspecify.annotations.Nullable;

/**
 * Difficulté visée par le tirage, déduite de la maîtrise moyenne du sujet des joueurs humains : un joueur expérimenté
 * qui découvre un sujet reste sur des questions accessibles.
 */
public final class QuestionLevelRules {

    public static final int MEDIUM_MIN_TOPIC_XP = 300;
    public static final int HARD_MIN_TOPIC_XP = 1_000;
    public static final int EXPERT_MIN_TOPIC_XP = 2_500;

    private QuestionLevelRules() {
    }

    /** Sans maîtrise connue, {@code MEDIUM}. */
    public static QuestionDifficulty targetFor(@Nullable TopicXp... topicXps) {
        int sum = 0;
        int count = 0;
        for (TopicXp topicXp : topicXps) {
            if (topicXp != null) {
                sum += topicXp.value();
                count++;
            }
        }
        if (count == 0) {
            return QuestionDifficulty.MEDIUM;
        }
        long average = Math.round((double) sum / count);
        if (average >= EXPERT_MIN_TOPIC_XP) {
            return QuestionDifficulty.EXPERT;
        }
        if (average >= HARD_MIN_TOPIC_XP) {
            return QuestionDifficulty.HARD;
        }
        if (average >= MEDIUM_MIN_TOPIC_XP) {
            return QuestionDifficulty.MEDIUM;
        }
        return QuestionDifficulty.EASY;
    }
}
