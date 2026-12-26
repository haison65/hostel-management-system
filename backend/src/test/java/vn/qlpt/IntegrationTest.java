package vn.qlpt;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * The whole application on a real PostgreSQL. Every test starts with empty tables and with the
 * clock at {@link TestClock#START}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = "JWT_SECRET=" + TestData.JWT_SECRET)
@AutoConfigureMockMvc
@Import({PostgresConfig.class, TestClock.Config.class, TestData.class, Overlap.class})
@ExtendWith(CleanStart.class)
public @interface IntegrationTest {}
