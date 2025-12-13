package fr.konexii.formulon.infrastructure

import org.scalatest.funspec.AnyFunSpec
import pdi.jwt.{JwtClaim, JwtCirce, JwtAlgorithm}

import fr.konexii.formulon.application.Admin
import java.security.KeyPairGenerator
import java.util.Base64
import java.time.Instant

class KeycloakTokenProcessorSuite extends AnyFunSpec {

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
      issuer = Some("test"),
      subject = Some("testUser"),
      audience = Some(Set("test")),
      expiration = Some(Instant.now().plusSeconds(40).getEpochSecond()),
      issuedAt = Some(Instant.now().getEpochSecond())
    ) + ("realm_access", ("roles", List("administrator"))) + ("groups", List()) + ("email", "test@test.com")
    JwtCirce.encode(claim, keyPair._2, JwtAlgorithm.RS256)
  }

  private val tokenProcessor: TokenProcessor = KeycloakTokenProcessor

  describe("The Keycloak token processor") {
    it("does not validate with an empty public key") {
      val result = tokenProcessor.decodeAndValidate("test", "")
      assert(result.isLeft)
    }

    it("validates with a correct public key") {
      val result =
        tokenProcessor.decodeAndValidate(createValidToken, keyPair._1)
      assertResult(Right(Admin()))(result)
    }
  }
}
