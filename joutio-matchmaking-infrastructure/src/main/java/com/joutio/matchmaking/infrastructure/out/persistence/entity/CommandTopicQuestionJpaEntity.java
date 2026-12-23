package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Set;

/** Côté commande : une question d'un sujet, ses langues et son approbation (theme). */
@Getter
@Setter
@Entity
@Table(name = "cmd_topic_question")
public class CommandTopicQuestionJpaEntity {

    @Id
    @Column(name = "question_id")
    private String questionId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "languages", nullable = false, columnDefinition = "jsonb")
    private Set<String> languages;

    @Column(name = "approved", nullable = false)
    private boolean approved;
}
