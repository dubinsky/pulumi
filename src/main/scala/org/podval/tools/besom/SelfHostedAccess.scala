package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.cloudflare.{ZeroTrustAccessApplication, ZeroTrustAccessApplicationArgs}
import besom.api.cloudflare.inputs.{ZeroTrustAccessApplicationDestinationArgs,
  ZeroTrustAccessApplicationPolicyArgs, ZeroTrustAccessApplicationPolicyIncludeArgs,
  ZeroTrustAccessApplicationPolicyIncludeEmailArgs}

// Self-hosted Access application for one tunnel route.
// Session duration defaults to 24h. allowedIdps is only `identityProvider.id`, and
// autoRedirectToIdentity is true, so login goes straight to that IdP (Google).
// The allow policy includes one email rule per address (OR). Nothing else is included.
// An empty list fails in requireAllowedEmails before the resource is built.
// domain is the hostname shown for the app. destinations is the public URI Access matches.
final class SelfHostedAccess(
  name: String,
  route: RemoteTunnel.Route,
  allowedEmails: Seq[String],
  identityProvider: GoogleAccessIdentityProvider,
  sessionDuration: SessionDuration = SessionDuration.Hours24
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  private val emails: Seq[String] = Names.requireAllowedEmails(allowedEmails)

  val application: Output[ZeroTrustAccessApplication] = ZeroTrustAccessApplication(
    Names.accessApplicationPulumiName(name),
    ZeroTrustAccessApplicationArgs(
      accountId = cloudFlare.accountId,
      name = name,
      `type` = Names.selfHostedAccessType,
      domain = route.hostname,
      sessionDuration = sessionDuration.value,
      autoRedirectToIdentity = Names.accessAutoRedirectToIdentity,
      allowedIdps = Seq(identityProvider.id),
      destinations = Seq(ZeroTrustAccessApplicationDestinationArgs(
        `type` = Names.accessPublicDestinationType,
        uri = route.hostname
      )),
      policies = Seq(ZeroTrustAccessApplicationPolicyArgs(
        name = Names.accessAllowPolicyName,
        decision = Names.accessAllowDecision,
        precedence = Names.accessPolicyPrecedence,
        includes = emails.map { email =>
          ZeroTrustAccessApplicationPolicyIncludeArgs(
            email = ZeroTrustAccessApplicationPolicyIncludeEmailArgs(email = email)
          )
        }
      ))
    ),
    ResourceOptions.cloudflare()
  )

  override protected def build(): Seq[Output[?]] = Seq(application)
