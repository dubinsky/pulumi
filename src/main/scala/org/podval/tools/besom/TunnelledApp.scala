package org.podval.tools.besom

import besom.{Context, Output}

// Combined RemoteTunnel + SelfHostedAccess for a single homelab app published on one
// hostname. Shares one parsed RemoteTunnel.Route across tunnel ingress, proxied DNS CNAME,
// and Cloudflare Access so the hostname and zone cannot drift out of sync.
// Validates allowed emails and the route before registering any resource.
final class TunnelledApp(
  name: String,
  hostname: String,
  zone: DnsZone,
  service: TunnelService,
  allowedEmails: Seq[String],
  identityProvider: GoogleAccessIdentityProvider,
  sessionDuration: SessionDuration = SessionDuration.Hours24
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  Names.requireAllowedEmails(allowedEmails)
  val route: RemoteTunnel.Route = RemoteTunnel.Route(hostname, zone, service)
  val tunnel: RemoteTunnel = RemoteTunnel(name, Seq(route))
  val access: SelfHostedAccess = SelfHostedAccess(name, route, allowedEmails, identityProvider, sessionDuration)

  def token: Output[String] = tunnel.token

  override protected def build(): Seq[Output[?]] = WithResources(Seq(tunnel, access))
