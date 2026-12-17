package org.podval.tools.besom

import besom.{Context, CustomResourceOptions, Output}
import besom.api.cloudflare.{DnsRecord, ZeroTrustTunnelCloudflared, ZeroTrustTunnelCloudflaredArgs,
  ZeroTrustTunnelCloudflaredConfig, ZeroTrustTunnelCloudflaredConfigArgs}
import besom.api.cloudflare.inputs.{ZeroTrustTunnelCloudflaredConfigConfigArgs,
  ZeroTrustTunnelCloudflaredConfigConfigIngressArgs, ZeroTrustTunnelCloudflaredConfigConfigIngressOriginRequestArgs}
import besom.api.random.{RandomBytes, RandomBytesArgs}

// besom-random. PluginVersions.random is an inline val. Besom rejects a runtime val
// in CustomResourceOptions. Same pin as the other providers.
def randomResourceOptions: CustomResourceOptions =
  CustomResourceOptions(
    version = PluginVersions.random
  )

// Remotely-managed tunnel. configSrc is cloudflare, so ingress is stored at Cloudflare
// and cloudflared in the homelab does not use a local YAML. The tunnel secret is 32
// random bytes from RandomBytes. That base64 string is tunnelSecret on the tunnel, and
// it is the `s` field of the run token. The token is Names.tunnelToken: standard base64
// of {"a": account, "s": secret, "t": uuid}, which is cloudflared's TunnelToken.Encode.
// Nothing calls the tunnel-token API, so a read-only preview does not need Tunnel Edit.
//
// `token` is a secret Output. A stack exports it (additionalExports). Pulumi prints
// [secret]. The value is not written to a file and is not logged.
//
// Ingress is Names.remoteTunnelIngress: the public hostname goes to `service` with
// httpHostHeader set to that hostname, then a catch-all http_status:404. The Host the
// origin sees is the public hostname, so an origin Google OIDC callback keeps its host.
// Cookie and Set-Cookie are forwarded. Nothing here filters headers.
// The proxied CNAME is `<tunnel uuid>.cfargotunnel.com`.
final class RemoteTunnel(
  name: String,
  hostname: String,
  zone: DnsZone,
  service: String
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  private val ingress = Names.remoteTunnelIngress(hostname, service)

  // Direct call, so preview registers the secret. 32 bytes. base64 is standard encoding.
  private val secretBytes: Output[RandomBytes] = RandomBytes(
    Names.tunnelSecretPulumiName(name),
    RandomBytesArgs(length = Names.tunnelSecretBytes),
    randomResourceOptions
  )

  val tunnel: Output[ZeroTrustTunnelCloudflared] = ZeroTrustTunnelCloudflared(
    Names.tunnelPulumiName(name),
    ZeroTrustTunnelCloudflaredArgs(
      accountId = cloudFlare.accountId,
      name = name,
      configSrc = Names.remoteTunnelConfigSrc,
      tunnelSecret = secretBytes.base64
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

  // Secret stack output material. Output.secret so a plain preview does not print it,
  // including when the random base64 output is not itself marked secret.
  val token: Output[String] =
    tunnel.id.flatMap { id =>
      secretBytes.base64.map { secretBase64 =>
        Names.tunnelToken(cloudFlare.accountId, id, secretBase64)
      }
    }.flatMap(value => Output.secret(value))

  override lazy val resources: Seq[Output[?]] = Seq(secretBytes, tunnel, config, cname, token)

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
