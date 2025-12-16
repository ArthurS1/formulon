package fr.konexii.formulon


import scala.concurrent.duration.{Duration, SECONDS}
import org.scalatest.funspec.AnyFunSpec
import pdi.jwt.{JwtClaim, JwtCirce, JwtAlgorithm}
import java.security.KeyPairGenerator
import java.util.Base64
import java.time.Instant

import sttp.client4.quick._

import fr.konexii.formulon.Main
import sttp.model.StatusCode

/*
 * Those tests are meant to be the most high level tests. They Run the server
 * make http requests and expect some specific answer / side effects.
 */
class AcceptanceSuite extends AnyFunSpec {

  // TODO : factorize this duplicated code
  type PublicKey = String
  type PrivateKey = String

  private lazy val keyPair: (PublicKey, PrivateKey) = {
    val encoder = Base64.getEncoder()
    val generator = KeyPairGenerator.getInstance("RSA")
    generator.initialize(512)
    val keyPair = generator.genKeyPair()
    (
      encoder.encodeToString(keyPair.getPublic().getEncoded()),
      encoder.encodeToString(keyPair.getPrivate().getEncoded())
    )
  }

  private def createValidToken: String = {
    val claim = JwtClaim(
      issuer = Some("http://localhost:8080"),
      subject = Some("testUser"),
      audience = Some(Set("test")),
      expiration = Some(Instant.now().plusSeconds(40).getEpochSecond()),
      issuedAt = Some(Instant.now().getEpochSecond())
    ) + ("realm_access", ("roles", List("administrator"))) + ("groups", List()) + ("email", "test@test.com")
    JwtCirce.encode(claim, keyPair._2, JwtAlgorithm.RS256)
  }

  private def withRunningServer(tests: => Unit): Unit = {
    import cats.effect._
    import cats.effect.unsafe.implicits.global

    val server = Main.run(List("--key", keyPair._1))
    val result = IO.race(server, IO.sleep(Duration(1, SECONDS)) >> IO.delay(tests)).unsafeRunSync()
    assert(result.isRight)
  }

  describe("A Server") {

    it("answers the ping") {
      withRunningServer {
        val response = quickRequest
          .get(uri"http://localhost:8080/ping")
          .send()
        assertResult(StatusCode.Ok)(response.code)
        assertResult("\"pong\"")(response.body)
      }
    }

    it("creates a new blueprint with authed route") {
      withRunningServer {
        val response = quickRequest
          .post(uri"http://localhost:8080/blueprint")
          .header("Authorization", s"Bearer $createValidToken")
          .body("""{ "name": "test" }""")
          .send()
        assertResult(StatusCode.Ok)(response.code)
      }

    }

  }

}
