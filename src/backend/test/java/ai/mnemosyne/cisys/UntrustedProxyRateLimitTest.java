/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import static io.restassured.RestAssured.given;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A client that is not a trusted proxy cannot choose its rate-limit window with a header. */
@QuarkusTest
@TestProfile(UntrustedProxyRateLimitTest.Profile.class)
class UntrustedProxyRateLimitTest {
  public static class Profile implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of(
          "quarkus.http.proxy.proxy-address-forwarding", "true",
          "quarkus.http.proxy.trusted-proxies", "192.0.2.1");
    }
  }

  @Inject PublicRateLimiter limiter;
  int requests;

  @BeforeEach
  void limit() {
    limiter = io.quarkus.arc.ClientProxy.unwrap(limiter);
    requests = limiter.requests;
    limiter.requests = 1;
    limiter.reset();
  }

  @AfterEach
  void restore() {
    limiter.requests = requests;
    limiter.reset();
  }

  @Test
  void theForwardedAddressIsIgnored() {
    given()
        .header("X-Forwarded-For", "203.0.113.1")
        .get("/api/stats/public")
        .then()
        .statusCode(200);
    given()
        .header("X-Forwarded-For", "203.0.113.2")
        .get("/api/stats/public")
        .then()
        .statusCode(429);
  }
}
