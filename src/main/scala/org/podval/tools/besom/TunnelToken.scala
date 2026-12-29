package org.podval.tools.besom

// Tunnel names, ingress, and the locally built run token.
private[besom] object TunnelToken:
  // Remotely-managed cloudflared. configSrc cloudflare: ingress lives in Cloudflare.
  // tunnelSecret is 32 random bytes, standard base64, generated here and sent on create.
  // The run token is built locally from that secret. No token API call.
  val remoteTunnelConfigSrc: String = "cloudflare"
  val tunnelCatchAllService: String = "http_status:404"
  val tunnelCnameSuffix: String = "cfargotunnel.com"
  // Cloudflare requires at least 32 bytes. cloudflared's own create uses 32.
  val tunnelSecretBytes: Int = 32

  // Pulumi id is the tunnel UUID, or the import id with the UUID in the last segment
  // (`<account id>/<uuid>`, or `accounts/<account id>/<uuid>`). The CNAME and the token
  // want the UUID. An empty segment fails and names the id; the id is not a secret.
  def cloudflareUuid(id: String): String =
    val slash = id.lastIndexOf('/')
    val uuid = if slash < 0 then id else id.substring(slash + 1)
    if uuid.isEmpty then
      throw IllegalArgumentException(s"Cloudflare resource id had no uuid: $id")
    uuid

  def tunnelCnameTarget(id: String): String =
    s"${cloudflareUuid(id)}.$tunnelCnameSuffix"

  // Host header sent to the origin is the public hostname. cloudflared's default is the
  // service host (127.0.0.1), which breaks Gramps Web's own Google OIDC.
  // Cookie and Set-Cookie are not in this spec: the tunnel forwards them, and there is
  // no header filter to turn off. The catch-all is last and has no hostname.
  final case class TunnelIngressRule(
    hostname: Option[String],
    service: String,
    httpHostHeader: Option[String]
  ) derives CanEqual

  def remoteTunnelIngress(routes: Seq[(String, String)]): Seq[TunnelIngressRule] =
    if routes.isEmpty then
      throw IllegalArgumentException("tunnel has no routes")
    val hostnames = routes.map(_._1)
    val duplicate = hostnames.diff(hostnames.distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(s"duplicate tunnel hostname: ${duplicate.head}")
    routes.map { (hostname, service) =>
      TunnelIngressRule(Some(hostname), service, Some(hostname))
    } :+ TunnelIngressRule(None, tunnelCatchAllService, None)

  // cloudflared TunnelToken.Encode (connection/connection.go): json.Marshal of
  // {a: account tag, s: secret bytes, t: tunnel UUID}, then base64.StdEncoding.
  // encoding/json writes []byte as standard base64, struct order a, s, t, no spaces.
  // `secretBase64` is that `s` value and the API's tunnel_secret. Failures name the
  // problem and do not include the secret.
  def tunnelToken(accountId: String, tunnelId: String, secretBase64: String): String =
    val uuid = cloudflareUuid(tunnelId)
    if accountId.isEmpty then
      throw IllegalArgumentException("tunnel token account id was empty")
    requireTunnelSecret(secretBase64)
    val json = s"""{"a":${jsonString(accountId)},"s":${jsonString(secretBase64)},"t":${jsonString(uuid)}}"""
    java.util.Base64.getEncoder.encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8))

  private def requireTunnelSecret(secretBase64: String): Unit =
    val decoded =
      try java.util.Base64.getDecoder.decode(secretBase64)
      catch case _: IllegalArgumentException =>
        throw IllegalArgumentException("tunnel secret was not standard base64")
    if decoded.length < tunnelSecretBytes then
      throw IllegalArgumentException("tunnel secret was shorter than 32 bytes")
    if java.util.Base64.getEncoder.encodeToString(decoded) != secretBase64 then
      throw IllegalArgumentException("tunnel secret was not standard base64")

  private def jsonString(value: String): String =
    val sb = new StringBuilder("\"")
    value.foreach {
      case '"' => sb.append("\\\"")
      case '\\' => sb.append("\\\\")
      case '\n' => sb.append("\\n")
      case '\r' => sb.append("\\r")
      case '\t' => sb.append("\\t")
      case c if c < ' ' => sb.append("\\u%04x".format(c.toInt))
      case c => sb.append(c)
    }
    sb.append('"')
    sb.toString
