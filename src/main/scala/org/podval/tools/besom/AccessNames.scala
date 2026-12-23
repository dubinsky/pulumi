package org.podval.tools.besom

// Access application names and Google OAuth config keys.
private[besom] object AccessNames:
  val accessSessionDuration: String = "24h"
  val selfHostedAccessType: String = "self_hosted"
  val accessAllowDecision: String = "allow"
  val accessAllowPolicyName: String = "allow-emails"
  val accessPolicyPrecedence: Int = 1
  val accessAutoRedirectToIdentity: Boolean = true
  val accessPublicDestinationType: String = "public"
  val googleIdentityProviderType: String = "google"
  
  
  // Team host is `podvalorg.cloudflareaccess.com`. The path is Cloudflare's, not the app's.
  def cloudflareAccessCallback(teamHost: String): String =
    s"https://$teamHost/cdn-cgi/access/callback"
  
  // Include rules are OR. One email per rule, order kept. Empty fails closed.
  def requireAllowedEmails(emails: Seq[String]): Seq[String] =
    Email.requireAllowed(emails).map(_.value)
  
  // Pulumi config namespace googleOAuth. One name per Google OAuth web client.
  // Keys are `<name>ClientId` and `<name>ClientSecret`, set with
  // `pulumi config set --secret googleOAuth:<name>ClientId`.
  // Inline so Config sees a constant. NonEmptyString rejects a runtime val, as CustomResourceOptions does.
  
  def googleOAuthClientIdKey(name: String): String =
    s"${requireGoogleOAuthClientName(name)}ClientId"
  
  def googleOAuthClientSecretKey(name: String): String =
    s"${requireGoogleOAuthClientName(name)}ClientSecret"
  
  def googleOAuthFullKey(key: String): String =
    s"${Names.googleOAuthNamespace}:$key"
  
  // fullKey is `googleOAuth:<name>ClientId` (or ClientSecret).
  def googleOAuthMissingSecret(fullKey: String): String =
    s"Missing required secret configuration '$fullKey'. Set it with `pulumi config set --secret $fullKey`."
  
  private def requireGoogleOAuthClientName(name: String): String =
    if name.isBlank then
      throw IllegalArgumentException("Google OAuth client name is empty")
    name
