/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.jwt.Claim;
import io.quarkus.test.security.jwt.JwtSecurity;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

/** Without an encryption key no webhook can be added, and nothing else breaks. */
@QuarkusTest
@TestProfile(NoSecretKeyProfile.class)
class WebhookMissingKeyTest {

  @Test
  @TestSecurity(user = "lead", roles = "lead")
  @JwtSecurity(claims = @Claim(key = "sub", value = "nokey-lead"))
  void addingAWebhookNeedsTheKey() {
    Long projectId = WebhookResourceTest.project("nokey-lead", false);
    given()
        .contentType(ContentType.JSON)
        .body(
            "{\"url\":\"https://hooks.example.com/x\",\"onFinished\":true,"
                + "\"onFailed\":false,\"onFixed\":false}")
        .post("/api/projects/" + projectId + "/webhooks")
        .then()
        .statusCode(400)
        .body("error", equalTo(WebhookResource.KEY_MISSING));
    given()
        .get("/api/projects/" + projectId + "/webhooks")
        .then()
        .statusCode(200)
        .body("$", hasSize(0));
  }
}
