package vn.qlpt.shared.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class TimeConfigTest {

  @Test
  void businessDateFollowsVietnamWhileTheServerRunsInUtc() {
    assertThat(ZoneId.systemDefault().getId()).as("set by surefire").isEqualTo("UTC");

    Clock clock = new TimeConfig().clock();
    Clock lateEvening = Clock.fixed(Instant.parse("2027-03-31T17:30:00Z"), clock.getZone());

    assertThat(LocalDate.now(lateEvening)).isEqualTo("2027-04-01");
  }
}
