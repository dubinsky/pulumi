package org.podval.tools.besom

import besom.{Config, Context, NonEmptyString, Output}

// Ordinary external OAuth web clients (client id `*.apps.googleusercontent.com`, custom
// redirect URIs) are not resources in besom-gcp 9.0.0.
//
// gcp.iap.Brand and gcp.iap.Client are the IAP OAuth Admin API. That API was shut down
// on 2026-03-19. While it existed, clients it created were locked to IAP: no custom
// redirect URI, and only an internal-org brand. Cloudflare Access and Gramps Web need
// https://<team>.cloudflareaccess.com/cdn-cgi/access/callback and
// https://<host>/api/oidc/callback/google.
//
// gcp.iam.OauthClient is a Workforce Identity Federation client. Its id is not an
// apps.googleusercontent.com client, and its scopes are cloud-platform / workforce
// openid / email / groups. Cloudflare's Google IdP and Gramps Web talk to
// accounts.google.com.
//
// The client id and secret are therefore Pulumi secret config in namespace googleOAuth.
// One name per web client. Keys are `<name>ClientId` and `<name>ClientSecret`.
// `cloudflareAccess` is shared by every Access app in the account. Each origin app
// with its own Google sign-in uses its own name (`gramps`).
// Set each with `pulumi config set --secret`. The outputs are marked secret even when
// that flag was omitted, so a preview does not print them. The yaml is plaintext
// unless --secret was used; the flag is required.
//
// Besom's requireString error names the bare key and suggests `pulumi config set <key>`,
// which writes the project namespace, not googleOAuth. A missing key is ConfigError
// whose message starts with "Missing required configuration variable". That failure is
// replaced so the message names `googleOAuth:<name>ClientId`. Any other failure propagates.
//
// Pass clientId and clientSecret to GoogleAccessIdentityProvider, or export them
// (additionalExports). Nothing is written to a file. The name must be non-empty;
// Names.googleOAuthClientIdKey checks that before any config read.
final class GoogleOAuthClient(name: String)(using Context):

  // Inline namespace. NonEmptyString rejects a runtime val here, the same way
  // CustomResourceOptions rejects one. Names.googleOAuthNamespace is that constant.
  private val config: Output[Config] = Config(Names.googleOAuthNamespace)

  val clientId: Output[String] = secret(Names.googleOAuthClientIdKey(name))
  val clientSecret: Output[String] = secret(Names.googleOAuthClientSecretKey(name))

  // key is built at runtime in Names. NonEmptyString.from accepts a literal or an
  // interpolation with a constant segment, not a value returned from a def.
  private def secret(key: String): Output[String] =
    val fullKey = Names.googleOAuthFullKey(key)
    val nes: NonEmptyString = NonEmptyString(key).getOrElse(
      throw IllegalArgumentException(s"Google OAuth config key is empty: $fullKey")
    )
    config
      .requireString(nes)
      .recoverWith {
        case error: besom.internal.ConfigError =>
          Names.googleOAuthMappedFailure(fullKey, error.getMessage) match
            case Some(message) => Output.fail(IllegalArgumentException(message))
            case None => Output.fail(error)
        case other =>
          Output.fail(other)
      }
      .flatMap(value => Output.secret(value))
