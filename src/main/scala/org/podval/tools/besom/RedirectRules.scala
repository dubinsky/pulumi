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
    s"""concat("https://$to", http.request.uri.path)"""
  
  // Host disjunction is parenthesized. In the rules language `and` binds tighter than `or`.
  def pathMatchExpression(hosts: Seq[String], path: String): String =
    s"""(${hostMatchExpression(hosts)}) and (http.request.uri.path eq "${UriPath(path).value}")"""
  
  // None is the zone apex and www. An empty list is not a redirect.
  def pathRedirectHosts(domain: String, path: String, hosts: Option[Seq[String]]): Seq[String] =
    val resolved = hosts.getOrElse(Seq(domain, s"www.$domain"))
    if resolved.isEmpty then
      throw IllegalArgumentException(s"path redirect $path in zone $domain has no hosts")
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
