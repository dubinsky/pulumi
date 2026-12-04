package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.cloudflare.{DnsRecord, GetZeroTrustTunnelCloudflaredTokenArgs, ZeroTrustTunnelCloudflared,
  ZeroTrustTunnelCloudflaredArgs, ZeroTrustTunnelCloudflaredConfig, ZeroTrustTunnelCloudflaredConfigArgs,
  getZeroTrustTunnelCloudflaredToken}
import besom.api.cloudflare.inputs.{ZeroTrustTunnelCloudflaredConfigConfigArgs,
  ZeroTrustTunnelCloudflaredConfigConfigIngressArgs, ZeroTrustTunnelCloudflaredConfigConfigIngressOriginRequestArgs}

// Remotely-managed tunnel. configSrc is cloudflare and tunnelSecret is unset: cloudflared
// in the homelab authenticates with the token, not a local YAML.
//
// Ingress is Names.remoteTunnelIngress: the public hostname goes to `service` with
// httpHostHeader set to that hostname, then a catch-all http_status:404. The Host the
// origin sees is the public hostname, so an origin Google OIDC callback keeps its host.
// Cookie and Set-Cookie are forwarded. Nothing here filters headers.
//
// The proxied CNAME is `<tunnel uuid>.cfargotunnel.com` on `host` in `zone`.
// The token is written to Keys/cloudflared-$name.token (mode 0600). tokenFilePath is
// that path. The token itself is not an output of this class and is not logged.
final class RemoteTunnel(
  name: String,
  hostname: String,
  zone: DnsZone,
  service: String
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  private val tokenFile = KeyFile.tunnelTokenFile(java.nio.file.Path.of(""), name)
  private val ingress = Names.remoteTunnelIngress(hostname, service)

  val tunnel: Output[ZeroTrustTunnelCloudflared] = ZeroTrustTunnelCloudflared(
    Names.tunnelPulumiName(name),
    ZeroTrustTunnelCloudflaredArgs(
      accountId = cloudFlare.accountId,
      name = name,
      configSrc = Names.remoteTunnelConfigSrc
    ),
    cloudflareResourceOptions()
  )

  // Direct call, not inside flatMap, so preview registers the config. tunnel.id is an Input.
  private val config: Output[ZeroTrustTunnelCloudflaredConfig] = ZeroTrustTunnelCloudflaredConfig(
    Names.tunnelConfigPulumiName(name),
    ZeroTrustTunnelCloudflaredConfigArgs(
      accountId = cloudFlare.accountId,
      tunnelId = tunnel.id.map(Names.cloudflareUuid),
      config = ZeroTrustTunnelCloudflaredConfigConfigArgs(
        ingresses = ingress.map(ingressArgs)
      )
    ),
    cloudflareResourceOptions()
  )

  private val cname: Output[DnsRecord] =
    zone.proxiedCname(Names.dnsLabel(hostname, zone.domain), tunnel.id.map(Names.tunnelCnameTarget))

  // The invoke result's token is secret in the provider schema. Mapping it keeps the path secret.
  // Do not print token. tunnelTokenText's failures do not include it.
  val tokenFilePath: Output[String] =
    getZeroTrustTunnelCloudflaredToken(
      GetZeroTrustTunnelCloudflaredTokenArgs(
        accountId = cloudFlare.accountId,
        tunnelId = tunnel.id.map(Names.cloudflareUuid)
      ),
      cloudflareInvokeOptions
    ).flatMap(_.token).map { token =>
      KeyFile.writeIfChanged(tokenFile, Names.tunnelTokenText(token))
    }

  override def resources: Seq[Output[?]] = Seq(tunnel, config, cname, tokenFilePath)

  private def ingressArgs(
    rule: Names.TunnelIngressRule
  ): ZeroTrustTunnelCloudflaredConfigConfigIngressArgs =
    ZeroTrustTunnelCloudflaredConfigConfigIngressArgs(
      hostname = rule.hostname,
      service = rule.service,
      originRequest = rule.httpHostHeader.map { header =>
        ZeroTrustTunnelCloudflaredConfigConfigIngressOriginRequestArgs(
          httpHostHeader = header
        )
      }
    )
