/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProductionConfigCheckTest {
  private static final Optional<String> STRONG = Optional.of("s3cret-value");

  @Test
  void acceptsRealSecretsWithoutProxy() {
    assertTrue(ProductionConfigCheck.problems(STRONG, STRONG, false, Optional.empty()).isEmpty());
  }

  @Test
  void refusesDevelopmentAndMissingSecrets() {
    List<String> problems =
        ProductionConfigCheck.problems(
            Optional.of("cisys"), Optional.empty(), false, Optional.empty());
    assertEquals(2, problems.size());
    assertTrue(problems.get(0).contains("DB_PASSWORD"));
    assertTrue(problems.get(1).contains("KEYCLOAK_ADMIN_CLIENT_SECRET"));
    assertEquals(
        1,
        ProductionConfigCheck.problems(Optional.of(" "), STRONG, false, Optional.empty()).size());
  }

  @Test
  void refusesForwardingFromEveryone() {
    List<String> problems = ProductionConfigCheck.problems(STRONG, STRONG, true, Optional.of(""));
    assertEquals(1, problems.size());
    assertTrue(problems.get(0).contains("TRUSTED_PROXIES"));
    assertTrue(
        ProductionConfigCheck.problems(STRONG, STRONG, true, Optional.of("10.0.0.0/8")).isEmpty());
  }
}
