package vn.qlpt.shared.time;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

  /** Business dates never depend on the time zone of the server. */
  public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  /** For answers of the API: the same moment, written with +07:00 as in SRS 7.8. */
  public static OffsetDateTime local(Instant moment) {
    return moment == null ? null : moment.atZone(BUSINESS_ZONE).toOffsetDateTime();
  }

  @Bean
  Clock clock() {
    return Clock.system(BUSINESS_ZONE);
  }
}
