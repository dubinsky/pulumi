package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.cloudflare.{DnsRecord, ZeroTrustTunnelCloudflared, ZeroTrustTunnelCloudflaredArgs,
  ZeroTrustTunnelCloudflaredConfig, ZeroTrustTunnelCloudflaredConfigArgs}
import besom.api.cloudflare.inputs.{ZeroTrustTunnelCloudflaredConfigConfigArgs,
  ZeroTrustTunnelCloudflaredConfigConfigIngressArgs, ZeroTrustTunnelCloudflaredConfigConfigIngressOriginRequestArgs}
import besom.api.random.{RandomBytes, RandomBytesArgs}

object RemoteTunnel:
  /** One public hostname published through a tunnel, parsed against its DNS zone. */
  final case class Route(
    hostname: String,
    zone: DnsZone,
    service: TunnelService
  ):
    private[besom] val label: String = ZoneLabel.parse(hostname, zone.domain).value

// Remotely-managed tunnel. configSrc is cloudflare, so ingress is stored at Cloudflare
// and cloudflared in the homelab does not use a local YAML. The tunnel secret is 32
// random bytes from RandomBytes. That base64 string is tunnelSecret on the tunnel, and
// it is the `s` field of the run token. The token is Names.tunnelToken: standard base64
// of {"a": account, "s": secret, "t": uuid}, which is cloudflared's TunnelToken.Encode.
// Nothing calls the tunnel-token API, so a read-only preview does not need Tunnel Edit.
//
// `token` is a secret Output. A stack puts it on a StackExports. Pulumi prints
// [secret]. The value is not written to a file and is not logged.
//
// Ingress is Names.remoteTunnelIngress: each route's public hostname goes to its `service`
// with httpHostHeader set to that hostname, in declaration order, then a catch-all
// http_status:404. The Host the origin sees is the public hostname, so an origin Google
// OIDC callback keeps its host. Cookie and Set-Cookie are forwarded. Nothing here filters
// headers. Each route gets a proxied CNAME to `<tunnel uuid>.cfargotunnel.com`.
final class RemoteTunnel(
  name: String,
  val routes: Seq[RemoteTunnel.Route]
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  // Validate routes and CNAME labels before registering RandomBytes, tunnel, or config.
  private val ingress = Names.remoteTunnelIngress(routes.map(route => route.hostname -> route.service.value))
  routes.foreach(route => route.zone.checkProxiedCname(route.label))

  // Direct call, so preview registers the secret. 32 bytes. base64 is standard encoding.
  private val secretBytes: Output[RandomBytes] = RandomBytes(
    Names.tunnelSecretPulumiName(name),
    RandomBytesArgs(length = Names.tunnelSecretBytes),
    ResourceOptions.random()
  )

  val tunnel: Output[ZeroTrustTunnelCloudflared] = ZeroTrustTunnelCloudflared(
    Names.tunnelPulumiName(name),
    ZeroTrustTunnelCloudflaredArgs(
      accountId = cloudFlare.accountId,
      name = name,
      configSrc = Names.remoteTunnelConfigSrc,
      tunnelSecret = secretBytes.base64
    ),
    ResourceOptions.cloudflare()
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
    ResourceOptions.cloudflare()
  )

  private val cnameTarget: Output[String] = tunnel.id.map(Names.tunnelCnameTarget)
  private val cnames: Seq[Output[DnsRecord]] =
    routes.map(route => route.zone.proxiedCname(route.label, cnameTarget))

  // Secret stack output material. Output.secret so a plain preview does not print it,
  // including when the random base64 output is not itself marked secret.
  val token: Output[String] =
    tunnel.id.flatMap { id =>
      secretBytes.base64.map { secretBase64 =>
        Names.tunnelToken(cloudFlare.accountId, id, secretBase64)
      }
    }.flatMap(value => Output.secret(value))

  override protected def build(): Seq[Output[?]] =
    Seq(secretBytes, tunnel, config) ++ cnames :+ token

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
