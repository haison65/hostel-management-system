package vn.qlpt;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

class CleanStart implements BeforeEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    ApplicationContext app = SpringExtension.getApplicationContext(context);
    // Every table refers to users, directly or not. TRUNCATE also passes the append-only triggers.
    app.getBean(JdbcTemplate.class).execute("TRUNCATE users CASCADE");
    app.getBean(TestClock.class).set(TestClock.START);
  }
}
