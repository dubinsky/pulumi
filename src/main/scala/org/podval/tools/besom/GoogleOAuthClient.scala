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
// getString returns None when the key is absent. That becomes the library error, which names
// `googleOAuth:<name>ClientId` and `pulumi config set --secret`. A value that is present and
// not a string stays Besom's decode error. Output.secret wraps the value: Besom's own secret
// mark checks the bare key, and Pulumi stores the namespaced key, so the wrap redacts a preview.
//
// Pass clientId and clientSecret to GoogleAccessIdentityProvider, or put them on a
// StackExports in the stack. Nothing is written to a file. The name must be non-empty;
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
    config.getString(nes).flatMap {
      case Some(value) => Output.secret(value)
      case None => Output.fail(IllegalArgumentException(Names.googleOAuthMissingSecret(fullKey)))
    }
