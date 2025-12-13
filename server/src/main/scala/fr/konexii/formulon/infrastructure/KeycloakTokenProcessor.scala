package fr.konexii.formulon.infrastructure

import pdi.jwt.{JwtAlgorithm, JwtCirce}

import cats.syntax.all._

import java.time.LocalDateTime

import io.circe._
import io.circe.syntax._
import io.circe.generic.semiauto._
import scala.util.Try

import fr.konexii.formulon.application._
import java.time.Instant
import java.time.ZoneId

case class RealmAccess(
    roles: List[String]
)

case class KeycloakToken(
    issuer: String,
    subject: String,
    audience: String,
    expires: LocalDateTime,
    issuedAt: LocalDateTime,
    realmAccess: RealmAccess,
    groups: Option[List[String]],
    email: String
)

object KeycloakTokenProcessor extends TokenProcessor {

  private implicit val decoderForRealmAccess: Decoder[RealmAccess] =
    deriveDecoder[RealmAccess]

  private implicit val encoderForRealmAccess: Encoder[RealmAccess] =
    deriveEncoder[RealmAccess]

  private implicit val decoderForLocalDateTimeAsUnixTimestamp
      : Decoder[LocalDateTime] = new Decoder[LocalDateTime] {
    def apply(c: HCursor): Decoder.Result[LocalDateTime] = for {
      unixTimestamp <- c.as[Long]
      localDateTime <- Either.fromTry(
        Try(
          LocalDateTime.ofInstant(
            Instant.ofEpochMilli(unixTimestamp),
            ZoneId.systemDefault()
          )
        )
      ).left.map(t => DecodingFailure.fromThrowable(t, c.history))
    } yield localDateTime
  }

  private implicit val decoderForKeycloakToken: Decoder[KeycloakToken] =
    new Decoder[KeycloakToken] {
      def apply(c: HCursor): Decoder.Result[KeycloakToken] = for {
        iss <- c.downField("iss").as[String]
        sub <- c.downField("sub").as[String]
        aud <- c.downField("aud").as[String]
        exp <- c
          .downField("exp")
          .as[LocalDateTime](decoderForLocalDateTimeAsUnixTimestamp)
        iat <- c
          .downField("iat")
          .as[LocalDateTime](decoderForLocalDateTimeAsUnixTimestamp)
        realmAccess <- c.downField("realm_access").as[RealmAccess]
        groups <- c.downField("groups").as[Option[List[String]]]
        email <- c.downField("email").as[String]
      } yield KeycloakToken(
        issuer = iss,
        subject = sub,
        audience = aud,
        expires = exp,
        issuedAt = iat,
        realmAccess,
        groups,
        email
      )
    }

  private implicit val encoderForKeycloakToken: Encoder[KeycloakToken] =
    new Encoder[KeycloakToken] {
      def apply(a: KeycloakToken): Json = Json.obj(
        ("iss", Json.fromString(a.issuer)),
        ("sub", Json.fromString(a.subject)),
        ("aud", Json.fromString(a.audience)),
        ("exp", a.expires.asJson),
        ("iat", a.issuedAt.asJson),
        ("realm_access", a.realmAccess.asJson),
        ("groups", a.groups.asJson),
        ("email", Json.fromString(a.email))
      )
    }

  private def validate(token: String, key: String): Try[Json] =
    JwtCirce
      .decodeJson(token, key, Seq(JwtAlgorithm.RS256))

  private def roleFrom(jwt: KeycloakToken): Either[KeycloakToken, Role] =
    jwt match {
      case KeycloakToken(
            _,
            _,
            _,
            _,
            _,
            RealmAccess(
              roles
            ),
            _,
            _
          ) if roles.contains("administrator") =>
        Right(Admin())
      case KeycloakToken(
            _,
            _,
            _,
            _,
            _,
            RealmAccess(
              roles
            ),
            Some(group :: _),
            email
          ) if roles.contains("editor") =>
        Right(Editor(group, email))
      case _ =>
        Left(jwt)
    }

  def decodeAndValidate(
      token: String,
      key: String
  ): Either[ErrorMessage, Role] = {
    for {
      json <- Either
        .fromTry(
          validate(token, key)
        )
        .left
        .map(t => s"Failed to validate JWT token : ${t.getMessage()}\n$token\n")
      jwt <- json
        .as[KeycloakToken]
        .left
        .map(err =>
          s"Failed to parse JWT (json decoding) : ${err.getMessage()}."
        )
      role <- roleFrom(jwt).left.map(incorrectToken =>
        s"Failed to match the JWT to a role ${incorrectToken}."
      )
    } yield role
  }

}
