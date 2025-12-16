package fr.konexii.formulon

import scala.jdk.CollectionConverters._
import scala.concurrent.duration.{Duration, MINUTES}

import cats.data._
import cats.implicits._
import cats.effect._
import cats.effect.std._

import com.comcast.ip4s.{Port, IpAddress}

import org.http4s._
import org.http4s.ember.server._
import org.http4s.server.middleware._

import fr.konexii.formulon.presentation.Routes
import fr.konexii.formulon.presentation.Cli._
import fr.konexii.formulon.application.Plugin
import fr.konexii.formulon.application.UnauthorizedException
import fr.konexii.formulon.builtins._

import java.util.ServiceLoader

import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

object Main extends IOApp {

  implicit def logger: Logger[IO] = Slf4jLogger.getLogger[IO]

  override def run(args: List[String]): IO[ExitCode] =
    argParser(args, Valid()) match {
      case conf: Valid if conf.help == true =>
        Console[IO]
          .println(usage)
          .map(_ => ExitCode(0))
      case conf: Valid =>
        infos(conf) >>
          (pluginsLoader(), optionParser(conf)).flatMapN {
            case (plugins, (port, ip)) =>
              server(conf, plugins ++ builtinPlugins, port, ip)
          }
      case Invalid(msg) =>
        Console[IO]
          .errorln(s"Configuration error: $msg")
          .map(_ => ExitCode(1))
    }

  private def infos(conf: Valid): IO[Unit] =
    banner().handleErrorWith(_ =>
      IO.println("Formulon started. Failed to load banner.")
    ) >>
      IO.println(s"port: ${conf.port}") >>
      IO.println(s"ip: ${conf.ip}")

  private def optionParser(conf: Valid): IO[(Port, IpAddress)] =
    (Port.fromInt(conf.port), IpAddress.fromString(conf.ip)) match {
      case (Some(port), Some(ip)) => IO((port, ip))
      case _ => IO.raiseError(new RuntimeException("Failed to parse options."))
    }

  private def pluginsLoader(): IO[List[Plugin]] =
    IO.delay(
      ServiceLoader.load(classOf[Plugin]).iterator().asScala.toList
    ).flatMap(plugins =>
      (if (plugins.isEmpty)
         IO.println(
           s"No external plugins loaded. Builtins: ${builtinPlugins.map(_.name).mkString(", ")}"
         )
       else
         IO.println(
           s"Loaded plugins: ${(plugins ++ builtinPlugins).map(_.name).mkString(", ")}."
         ))
        >> IO(plugins)
    )

  private lazy val builtinPlugins: List[Plugin] = List(Text() /*, Select()*/ )

  private def server(
      conf: Valid,
      plugins: List[Plugin],
      port: Port,
      ip: IpAddress
  ): IO[ExitCode] = {
    EmberServerBuilder
      .default[IO]
      .withHost(ip)
      .withPort(port)
      .withShutdownTimeout(Duration(0, MINUTES))
      .withHttpApp(
        defaultMidlewares(
          new Routes(
            new infrastructure.PostgresRepositories[IO](
              conf.dbHost,
              conf.dbPort,
              conf.dbDatabase,
              conf.dbUser,
              conf.dbPass,
              plugins
            ),
            plugins,
            conf.secretKey
          ).routes
        ).orNotFound
      )
      .build
      .use(_ => IO.never)
      .as(ExitCode.Success)
  }

  private def defaultMidlewares: HttpRoutes[IO] => HttpRoutes[IO] = {
    type OptionTIO[A] = OptionT[IO, A]

    val responseLogging: HttpRoutes[IO] => HttpRoutes[IO] = ResponseLogger(logHeaders = true, logBody = true, OptionT.liftK)
    val requestLogging: HttpRoutes[IO] => HttpRoutes[IO] = RequestLogger(logHeaders = true, logBody = true, OptionT.liftK)
    val errorHandling: HttpRoutes[IO] => HttpRoutes[IO] = ErrorHandling.Custom.recoverWith(_) {
          case e: UnauthorizedException =>
            OptionT.liftF(
              for {
                _ <- Logger[IO].warn(e)(
                  s"""Authorization failure : ${e.getMessage()}"""
                )
              } yield Response[IO](status = Status.Forbidden)
                .withEntity("Unauthorized to interact with this resource.")
            )
          case e: Exception =>
            OptionT.liftF(
              for {
                _ <- Logger[IO].error(e)(
                  s"""An error was never caught : ${e.getMessage()}"""
                )
              } yield Response[IO](status = Status.InternalServerError)
            )
        }
    val cors: HttpRoutes[IO] => HttpRoutes[IO] = CORS.policy.withAllowOriginAll.apply[OptionTIO, IO]

    cors >>> requestLogging >>> errorHandling >>> responseLogging
  }
}
