/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THIS PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.annotations.QuarkusMain;
import java.util.Arrays;

/**
 * Starts the server, or with {@code admin} as the first argument runs {@link CisysAdmin} without
 * starting it, so a native binary carries both.
 */
@QuarkusMain
public final class Main {
  private Main() {}

  /** Runs the server or the admin command. */
  public static void main(String... args) {
    if (args.length > 0 && "admin".equals(args[0])) {
      CisysAdmin.main(Arrays.copyOfRange(args, 1, args.length));
      return;
    }
    Quarkus.run(args);
  }
}
