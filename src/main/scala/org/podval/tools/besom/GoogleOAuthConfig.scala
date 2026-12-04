package org.podval.tools.besom

import besom.{Config, Context, Output}

import java.nio.file.Path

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
// The client id and secret are therefore Pulumi secret config in namespace googleOAuth:
//   accessClientId, accessClientSecret  — Cloudflare Access
//   appClientId, appClientSecret        — the origin app's own Google sign-in
// Set each with `pulumi config set --secret`. This class marks the outputs secret even
// when that flag was omitted, so a preview does not print them. The yaml is plaintext
// unless --secret was used; the flag is required.
//
// The Access pair is only an input to GoogleAccessIdentityProvider. The app pair is
// written to Keys/google-oauth-$appName.json (mode 0600) for the homelab. The path is
// the value of appKeyFilePath. The json is not an output and is not logged.
final class GoogleOAuthConfig(
  appName: String
)(using ctx: Context) extends WithResources:

  // Literal namespace. Names.googleOAuthNamespace is the same text; NonEmptyString
  // rejects a val here, the same way CustomResourceOptions rejects one.
  private val config: Output[Config] = Config("googleOAuth")

  // Path.of("") is the directory that contains Pulumi.yaml. See KeyFile.
  private val appKeyFile: Path = KeyFile.googleOAuthFile(java.nio.file.Path.of(""), appName)

  val accessClientId: Output[String] = secret("accessClientId")
  val accessClientSecret: Output[String] = secret("accessClientSecret")
  val appClientId: Output[String] = secret("appClientId")
  val appClientSecret: Output[String] = secret("appClientSecret")

  // Forces the write. Derived from the secrets, so Pulumi treats the path as secret too.
  // The value is only the path.
  val appKeyFilePath: Output[String] =
    for
      id <- appClientId
      secretValue <- appClientSecret
    yield KeyFile.writeIfChanged(appKeyFile, Names.googleOAuthJson(id, secretValue))

  override def resources: Seq[Output[?]] = Seq(appKeyFilePath)

  // inline so requireString sees the literal. A String parameter is not a NonEmptyString.
  private inline def secret(inline key: String): Output[String] =
    config.requireString(key).flatMap(value => Output.secret(value))
