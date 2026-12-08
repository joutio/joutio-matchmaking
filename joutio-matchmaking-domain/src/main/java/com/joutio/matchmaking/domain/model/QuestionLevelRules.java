package com.joutio.matchmaking.domain.model;

/**
 * Difficulté cible des questions, déduite de la maîtrise du sujet des joueurs humains (les maîtrises absentes, celle
 * du bot, sont ignorées).
 */
public interface QuestionLevelRules {

    int MEDIUM_MIN_TOPIC_XP = 300;
    int HARD_MIN_TOPIC_XP = 1_000;
    int EXPERT_MIN_TOPIC_XP = 2_500;

    /**
     * Difficulté déduite de la **maîtrise du sujet** (XP cumulée dans le thème), et non plus du
     * niveau de compte : un joueur très expérimenté qui découvre un sujet reste sur des questions
     * accessibles.
     */
    static DrawnQuestionDifficulty targetForTopicXp(Integer... topicXps) {
        double sum = 0;
        int count = 0;
        for (Integer topicXp : topicXps) {
            if (topicXp != null) {
                sum += topicXp;
                count++;
            }
        }
        if (count == 0) {
            return DrawnQuestionDifficulty.MEDIUM;
        }
        int average = (int) Math.round(sum / count);
        if (average >= EXPERT_MIN_TOPIC_XP) {
            return DrawnQuestionDifficulty.EXPERT;
        }
        if (average >= HARD_MIN_TOPIC_XP) {
            return DrawnQuestionDifficulty.HARD;
        }
        if (average >= MEDIUM_MIN_TOPIC_XP) {
            return DrawnQuestionDifficulty.MEDIUM;
        }
        return DrawnQuestionDifficulty.EASY;
    }
}
