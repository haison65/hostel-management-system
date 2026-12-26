package vn.qlpt.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;

/**
 * Five failures within 15 minutes block the pair of email and IP for 15 minutes (FR-AUTH-02). Kept
 * in memory: the schema has no table for it, and a restart only forgives a few guesses.
 */
@Component
class LoginAttempts {

  private static final int LIMIT = 5;
  private static final Duration WINDOW = Duration.ofMinutes(15);

  private record Pair(String email, String ip) {}

  /** Times of the failures, oldest first, never more than LIMIT. */
  private final Map<Pair, List<Instant>> failures = new ConcurrentHashMap<>();

  private final Clock clock;
  private volatile Instant nextCleanup = Instant.EPOCH;

  LoginAttempts(Clock clock) {
    this.clock = clock;
  }

  /**
   * Call before checking the password. The attempt counts as a failure until {@link #clear}, so
   * that parallel guesses cannot all pass before the first one is counted.
   */
  void begin(String email, String ip) {
    Instant now = clock.instant();
    cleanUp(now);
    failures.compute(
        new Pair(email, ip),
        (pair, times) -> {
          List<Instant> recent = new ArrayList<>(times == null ? List.of() : times);
          if (recent.size() == LIMIT && isRecent(recent.getLast(), now)) {
            throw blocked(Duration.between(now, recent.getLast().plus(WINDOW)));
          }
          recent.removeIf(time -> !isRecent(time, now));
          recent.add(now);
          return recent;
        });
  }

  void clear(String email, String ip) {
    failures.remove(new Pair(email, ip));
  }

  /** Forgets old pairs now and then, or made-up emails would fill the memory. */
  private void cleanUp(Instant now) {
    if (now.isBefore(nextCleanup)) {
      return;
    }
    nextCleanup = now.plus(WINDOW);
    failures.values().removeIf(times -> !isRecent(times.getLast(), now));
  }

  private static boolean isRecent(Instant time, Instant now) {
    return time.plus(WINDOW).isAfter(now);
  }

  private static AppException blocked(Duration left) {
    return new AppException(
        ErrorCode.TOO_MANY_ATTEMPTS,
        "Thử lại sau %d phút".formatted(left.plusSeconds(59).toMinutes()));
  }
}
