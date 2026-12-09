package com.joutio.matchmaking.application.saga;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * Observabilité des échecs de préparation d'une salle : une ligne WARN par échec, avec le motif, le contexte de l'étape
 * et la cause déballée, et le compteur {@code joutio_room_failures_total{reason}}. N'émet aucune commande.
 */
@Component
public class RoomFailureRecorder {

    private static final Logger logger = LoggerFactory.getLogger(RoomFailureRecorder.class);

    static final String METRIC = "joutio.room.failures";

    private final MeterRegistry meterRegistry;

    public RoomFailureRecorder(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /** {@code context} décrit l'étape au format {@code clé=valeur} ; {@code cause} est absente d'un échec métier. */
    public void record(RoomIdentifier roomId, RoomFailureReason reason, String context, @Nullable Throwable cause) {
        Throwable root = unwrap(cause);
        if (root == null) {
            logger.warn("Échec de salle: roomId={}, reason={}, {}", roomId, reason, context);
        } else {
            logger.warn("Échec de salle: roomId={}, reason={}, {}, cause={}: {}",
                    roomId,
                    reason,
                    context,
                    root.getClass().getName(),
                    root.getMessage(),
                    root);
        }
        Counter.builder(METRIC)
                .description("Salles échouées pendant la préparation, par motif")
                .tag("reason", reason.name())
                .register(meterRegistry)
                .increment();
    }

    /** Vrai si l'échec est un délai d'étape dépassé ({@code orTimeout}). */
    public static boolean isTimeout(Throwable failure) {
        return unwrap(failure) instanceof TimeoutException;
    }

    private static @Nullable Throwable unwrap(@Nullable Throwable failure) {
        Throwable current = failure;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
