package vn.qlpt;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.LockSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Lets a request run into another transaction at an exact point, instead of hoping for it. */
public class Overlap {

  private final JdbcTemplate jdbc;
  private final TransactionTemplate transaction;

  Overlap(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
    this.jdbc = jdbc;
    this.transaction = new TransactionTemplate(transactions);
  }

  /** One transaction does both steps. The request starts after the first and has to wait. */
  public <T> T during(Runnable firstStep, Runnable secondStep, Callable<T> request)
      throws Exception {
    try (ExecutorService other = Executors.newSingleThreadExecutor()) {
      Future<T> answer =
          transaction.execute(tx -> {
            firstStep.run();
            Future<T> started = other.submit(request);
            waitForABlockedQuery();
            secondStep.run();
            return started;
          });
      return answer.get();
    }
  }

  private void waitForABlockedQuery() {
    for (int i = 0; i < 100; i++) {
      if (jdbc.queryForObject("SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class)
          > 0) {
        return;
      }
      LockSupport.parkNanos(Duration.ofMillis(50).toNanos());
    }
    throw new AssertionError("The request did not wait for the transaction");
  }
}
