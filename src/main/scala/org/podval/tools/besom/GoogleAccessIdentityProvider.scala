package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.cloudflare.{ZeroTrustAccessIdentityProvider, ZeroTrustAccessIdentityProviderArgs}
import besom.api.cloudflare.inputs.ZeroTrustAccessIdentityProviderConfigArgs

// Account Google IdP. type google. clientId and clientSecret are Outputs, usually
// GoogleOAuthClient("cloudflareAccess").clientId and .clientSecret. That client is
// shared by every Access app in the account.
// Pulumi name is `accessIdentityProvider:<name>` (default `accessIdentityProvider:Google`).
// Cloudflare provider 6.20.0 fails to plan an Access application whose allowed_idps
// points at an identity provider created in the same run. Apply this resource first
// with `pulumi up --target`. Besom then errors on the outputs of the resources it
// skipped. That error is harmless. The provider warns that an Access application
// cannot be destroyed through Terraform.
// redirectUrl is computed by Cloudflare (`https://<team>.cloudflareaccess.com/cdn-cgi/access/callback`);
// this resource does not set it. appsDomain stays unset, so a Gmail address can pass the
// IdP and the application's email list is what limits who gets in.
// The one-time PIN IdP already on the account is left in place. An application that lists
// only this IdP does not offer the PIN.
final class GoogleAccessIdentityProvider(
  clientId: Output[String],
  clientSecret: Output[String],
  name: String = "Google"
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  val provider: Output[ZeroTrustAccessIdentityProvider] = ZeroTrustAccessIdentityProvider(
    Names.accessIdentityProviderPulumiName(name),
    ZeroTrustAccessIdentityProviderArgs(
      accountId = cloudFlare.accountId,
      name = name,
      `type` = Names.googleIdentityProviderType,
      config = ZeroTrustAccessIdentityProviderConfigArgs(
        clientId = clientId,
        clientSecret = clientSecret
      )
    ),
    ResourceOptions.cloudflare()
  )

  // UUID, or the last segment when the provider id is the import form. SelfHostedAccess
  // puts this in allowedIdps.
  val id: Output[String] = provider.id.map(Names.cloudflareUuid)

  override protected def build(): Seq[Output[?]] = Seq(provider)
