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

  def hostMatchExpression(hosts: Seq[String]): String =
    hosts.map(host => s"""(http.host eq "${Hostname(host).value}")""").mkString(" or ")

  def hostRedirectTargetExpression(to: String): String =
    s"""concat("https://${Hostname(to).value}", http.request.uri.path)"""

  // Host disjunction is parenthesized. In the rules language `and` binds tighter than `or`.
  def pathMatchExpression(hosts: Seq[String], path: String): String =
    s"""(${hostMatchExpression(hosts)}) and (http.request.uri.path eq "${UriPath(path).value}")"""

  // None is the zone apex and www. An empty list is not a redirect.
  def pathRedirectHosts(domain: String, path: String, hosts: Option[Seq[String]]): Seq[String] =
    val resolved = hosts.getOrElse(Seq(domain, s"www.$domain"))
    if resolved.isEmpty then
      throw IllegalArgumentException(s"path redirect $path in zone $domain has no hosts")
    resolved

  // Absolute http(s) URL parsed by java.net.URI. Scheme match is case-insensitive; the value is sent unchanged.
  // A missing scheme is sent unchanged and browsers treat it as a relative path.
  // Userinfo is rejected: this target is a public Location, and credentials do not belong in it.
  // preserveQueryString is true, so Cloudflare drops a query on this target.
  def requireAbsoluteUrl(to: String): String =
    if to.exists(_.isWhitespace) then
      throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
    val uri =
      try java.net.URI(to)
      catch
        case _: java.net.URISyntaxException =>
          throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
    val scheme = Option(uri.getScheme).map(_.toLowerCase(java.util.Locale.ROOT)).getOrElse("")
    val host = Option(uri.getHost).getOrElse("")
    if (scheme != "http" && scheme != "https") || host.isEmpty || uri.getRawUserInfo != null then
      throw IllegalArgumentException(s"path redirect target is not an absolute URL: $to")
    if uri.getRawQuery != null then
      throw IllegalArgumentException(
        s"path redirect target must not include a query; preserveQueryString drops it: $to"
      )
    to

  // Only resolved path-redirect hosts. A mixed-case zone domain fails only when those hosts include it.
  def requireLowercasePathRedirectHost(domain: String, host: String): Unit =
    if host != host.toLowerCase(java.util.Locale.ROOT) then
      throw IllegalArgumentException(s"path redirect host $host is not lowercase in zone $domain")

  // Constructor and pathRedirectRule share this check so a bad path, target, or host fails
  // before Zone() and again when the rule is built.
  def requirePathRedirect(
    domain: String,
    path: String,
    to: String,
    hosts: Option[Seq[String]]
  ): Seq[String] =
    UriPath(path)
    requireAbsoluteUrl(to)
    val resolved = pathRedirectHosts(domain, path, hosts)
    resolved.foreach { host =>
      Hostname(host)
      requireLowercasePathRedirectHost(domain, host)
    }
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
      case ApexMode.Alias => Some(HostRedirect(Seq(domain, s"www.$domain"), www))
      case ApexMode.GoogleOrigin => Some(HostRedirect(Seq(domain), s"www.$domain"))
      case ApexMode.Ordinary => None

  def pathRulesetDescription(domain: String): String = s"$domain path redirects"

  // Host note, then path note. The rules themselves are path, then host.
  def rulesetDescription(hostNote: Option[String], pathNote: Option[String]): String =
    (hostNote.toSeq ++ pathNote.toSeq).mkString("; ")

  def redirectRulesInOrder[A](pathRules: Seq[A], hostRule: Option[A]): Seq[A] =
    pathRules ++ hostRule.toSeq
