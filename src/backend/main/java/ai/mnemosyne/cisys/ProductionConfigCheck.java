/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Refuses to start a production build with the development secrets or an open proxy setting. */
@ApplicationScoped
public class ProductionConfigCheck {
  static final String DEVELOPMENT_SECRET = "cisys";

  @ConfigProperty(name = "quarkus.datasource.password")
  Optional<String> databasePassword;

  @ConfigProperty(name = "cisys.keycloak.admin-client-secret")
  Optional<String> keycloakSecret;

  @ConfigProperty(name = "quarkus.http.proxy.proxy-address-forwarding", defaultValue = "false")
  boolean proxyForwarding;

  @ConfigProperty(name = "quarkus.http.proxy.trusted-proxies")
  Optional<String> trustedProxies;

  void onStart(@Observes StartupEvent event) {
    if (LaunchMode.current() != LaunchMode.NORMAL) {
      return;
    }
    List<String> problems =
        problems(databasePassword, keycloakSecret, proxyForwarding, trustedProxies);
    if (!problems.isEmpty()) {
      throw new IllegalStateException(
          "Refusing to start in production: " + String.join("; ", problems));
    }
  }

  static List<String> problems(
      Optional<String> databasePassword,
      Optional<String> keycloakSecret,
      boolean proxyForwarding,
      Optional<String> trustedProxies) {
    List<String> problems = new ArrayList<>();
    if (weak(databasePassword)) {
      problems.add("set DB_PASSWORD to a password other than the development default");
    }
    if (weak(keycloakSecret)) {
      problems.add(
          "set KEYCLOAK_ADMIN_CLIENT_SECRET to a secret other than the development default");
    }
    if (proxyForwarding && trustedProxies.map(String::isBlank).orElse(true)) {
      // Without a list Quarkus trusts X-Forwarded-For from anyone.
      problems.add("set TRUSTED_PROXIES when PROXY_ADDRESS_FORWARDING is on");
    }
    return problems;
  }

  private static boolean weak(Optional<String> secret) {
    return secret.map(String::isBlank).orElse(true) || secret.get().equals(DEVELOPMENT_SECRET);
  }
}
