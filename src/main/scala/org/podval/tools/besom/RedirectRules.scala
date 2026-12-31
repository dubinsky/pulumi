package org.podval.tools.besom

// Cloudflare redirect and config-rule strings.
private[besom] object RedirectRules:
  val rulesetEntrypointName: String = "default"
  val rulesetPhase: String = "http_request_dynamic_redirect"
  val configRulesetPhase: String = "http_config_settings"
  val rulesetKind: String = "zone"
  val configRuleAction: String = "set_config"
  val bucketSslMode: String = "flexible"

  val redirectStatusCode: Int = 301
  val redirectPreserveQueryString: Boolean = true

  // Expression hosts are lowercased. Pulumi logical names keep the caller's domain case.
  def expressionHost(host: String): String =
    Hostname(host.toLowerCase(java.util.Locale.ROOT)).value

  def hostMatchExpression(hosts: Seq[String]): String =
    hosts.map(host => s"""(http.host eq "${expressionHost(host)}")""").mkString(" or ")

  def hostRedirectTargetExpression(to: String): String =
    s"""concat("https://${expressionHost(to)}", http.request.uri.path)"""

  // Host disjunction is parenthesized. In the rules language `and` binds tighter than `or`.
  def pathMatchExpression(hosts: Seq[String], path: String): String =
    s"""(${hostMatchExpression(hosts)}) and (http.request.uri.path eq "${UriPath(path).value}")"""

  // None is the zone apex and www. An empty list is not a redirect.
  def pathRedirectHosts(domain: String, path: String, hosts: Option[Seq[String]]): Seq[String] =
    val resolved = hosts.getOrElse(Seq(domain, s"www.$domain"))
    if resolved.isEmpty then
      throw IllegalArgumentException(s"path redirect $path in zone $domain has no hosts")
    resolved.map(expressionHost)

  // Absolute http(s) URL parsed by java.net.URI. Scheme match is case-insensitive.
  // A Unicode host is converted with IDN.toASCII; the rest of the URL is unchanged.
  // An underscore host stays rejected. Userinfo is rejected: this target is a public Location.
  // preserveQueryString is true, so Cloudflare drops a query on this target.
  def requireAbsoluteUrl(to: String): String =
    if to.exists(_.isWhitespace) then
      throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
    val ascii = asciiHostUrl(to)
    val uri =
      try java.net.URI(ascii).parseServerAuthority()
      catch
        case _: java.net.URISyntaxException =>
          throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
    val scheme = Option(uri.getScheme).map(_.toLowerCase(java.util.Locale.ROOT)).getOrElse("")
    val host = Option(uri.getHost).getOrElse("")
    if (scheme != "http" && scheme != "https") || host.isEmpty || uri.getRawUserInfo != null then
      throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
    if emptyPort(uri) then
      throw IllegalArgumentException(s"path redirect target has an empty port: $to")
    val port = uri.getPort
    if port == 0 || port > 65535 then
      throw IllegalArgumentException(s"path redirect target port is out of range: $to")
    if uri.getRawQuery != null then
      throw IllegalArgumentException(
        s"path redirect target must not include a query; preserveQueryString drops it: $to"
      )
    ascii

  // java.net.URI reports a missing port and an empty port as -1. The raw authority keeps the colon.
  private def emptyPort(uri: java.net.URI): Boolean =
    val authority = Option(uri.getRawAuthority).getOrElse("")
    authority.endsWith(":")

  // Convert only the host. Scheme, userinfo, port, path, query, and fragment stay as written.
  private def asciiHostUrl(to: String): String =
    val schemeLength =
      if to.regionMatches(true, 0, "https://", 0, "https://".length) then "https://".length
      else if to.regionMatches(true, 0, "http://", 0, "http://".length) then "http://".length
      else 0
    if schemeLength == 0 then to
    else
      val rest = to.drop(schemeLength)
      val authority = rest.takeWhile(ch => ch != '/' && ch != '?' && ch != '#')
      val suffix = rest.drop(authority.length)
      val hostPort =
        if authority.contains('@') then authority.reverse.takeWhile(_ != '@').reverse
        else authority
      val userinfo =
        if authority.contains('@') then authority.dropRight(hostPort.length)
        else ""
      val (host, port) =
        if hostPort.startsWith("[") then
          val close = hostPort.indexOf(']')
          if close < 0 then (hostPort, "")
          else (hostPort.take(close + 1), hostPort.drop(close + 1))
        else
          val colon = hostPort.lastIndexOf(':')
          if colon < 0 then (hostPort, "")
          else (hostPort.take(colon), hostPort.drop(colon))
      val asciiHost =
        if host.startsWith("[") || host.forall(_ < 128) then host
        else
          try java.net.IDN.toASCII(host)
          catch
            case _: IllegalArgumentException =>
              throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
      to.take(schemeLength) + userinfo + asciiHost + port + suffix

  // Constructor and pathRedirectRule share this check so a bad path, target, or host fails
  // before Zone() and again when the rule is built. Returned hosts are lowercase.
  def requirePathRedirect(
    domain: String,
    path: String,
    to: String,
    hosts: Option[Seq[String]]
  ): Seq[String] =
    UriPath(path)
    requireAbsoluteUrl(to)
    val resolved = pathRedirectHosts(domain, path, hosts)
    resolved.foreach(Hostname(_))
    resolved

  def hostRuleDescription(hosts: Seq[String], to: String): String =
    s"${hosts.mkString(", ")} -> $to"

  def hostRulesetDescription(domain: String, to: String): String =
    s"$domain -> $to"

  def pathRuleDescription(path: String, to: String): String =
    s"$path -> $to"

  final case class HostRedirect(hosts: Seq[String], to: String) derives CanEqual

  def hostRedirectFor(domain: String, www: String, mode: ApexMode): Option[HostRedirect] =
    mode match
      case ApexMode.Alias =>
        Some(HostRedirect(Seq(domain, s"www.$domain").map(expressionHost), expressionHost(www)))
      case ApexMode.GoogleOrigin =>
        Some(HostRedirect(Seq(expressionHost(domain)), expressionHost(s"www.$domain")))
      case ApexMode.Ordinary => None

  def pathRulesetDescription(domain: String): String = s"$domain path redirects"

  // Host note, then path note. The rules themselves are path, then host.
  def rulesetDescription(hostNote: Option[String], pathNote: Option[String]): String =
    (hostNote.toSeq ++ pathNote.toSeq).mkString("; ")

  def redirectRulesInOrder[A](pathRules: Seq[A], hostRule: Option[A]): Seq[A] =
    pathRules ++ hostRule.toSeq
