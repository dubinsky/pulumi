package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.cloudflare.{DnsRecord, DnsRecordArgs, Ruleset, RulesetArgs, Zone, ZoneArgs, ZoneDnssec, ZoneDnssecArgs,
  ZoneSetting, ZoneSettingArgs}
import besom.api.cloudflare.inputs.{DnsRecordDataArgs, RulesetRuleActionParametersArgs,
  RulesetRuleActionParametersFromValueArgs, RulesetRuleActionParametersFromValueTargetUrlArgs, RulesetRuleArgs,
  ZoneAccountArgs}
import besom.json.{JsNumber, JsString}
import besom.types.ResourceId

object DnsZone:
  // Stacks pass these. The literal is on Names so tests can lock it without loading Besom.
  val GOOGLEHOSTED: String = Names.googleHostedCname
  val BUCKET: String = Names.bucketCname

  /** Exact-path 301. `path` starts with `/` and is `http.request.uri.path`
    * (no query, fragment, backslash, quote, or whitespace). `to` is an absolute
    * URL parsed as `http` or `https` in any case, with a host and no userinfo.
    * Userinfo is rejected because the target is a public `Location`. An IPv6 host is allowed.
    * `to` must not include a query: the rule sets `preserveQueryString`, and Cloudflare
    * then replaces any query on the target with the request query, or drops it when the
    * request has none. A fragment on `to` is kept. A Unicode host in `to` is converted with
    * `IDN.toASCII`; the rest of the URL is unchanged. An underscore host stays rejected.
    * Resolved `hosts` are lowercased for the match expression. Pulumi names keep the zone domain
    * as given. `hosts` defaults to the zone apex and `www`. An empty list fails before the zone is registered.
    * Hosts must be proxied by this `DnsZone`. A host proxied only by a later `proxiedCname`
    * (such as a tunnel hostname) is rejected. Google Sites default hosts fail, so pass
    * `hosts = Some(Seq(domain))`.
    */
  final case class PathRedirect(path: String, to: String, hosts: Option[Seq[String]] = None)

  /** Auxiliary domain: orange-cloud dummy A for `@` and `www`, 301 to `https://$canonical`. */
  def alias(
    domain: String,
    canonical: String
  )(using Context, CloudFlare): DnsZone =
    DnsZone(domain = domain, web = Web.Alias(canonical))

  /** Auxiliary domains sharing one canonical host, in declaration order. */
  def aliases(
    canonical: String
  )(
    domains: String*
  )(using Context, CloudFlare): Seq[DnsZone] =
    domains.map(alias(_, canonical))

  /** DMARC `p=` value. `rua` is an optional list of mailboxes; the library writes comma-separated
    * `mailto:` URIs. Omitting `rua` writes no `rua`. An explicit empty list fails.
    * A list is `None(Seq("reports@example.test"))`. A single mailbox is the string overload
    * `None("reports@example.test")`. Duplicate mailboxes fail case-insensitively.
    * `mailto:`, `,`, `!`, and `;` fail.
    * Workspace zones default to `None` with no `rua`. Names with no mail default to `Reject` with no `rua`.
    */
  enum DmarcPolicy derives CanEqual:
    case None(rua: Option[Seq[String]] = Option.empty)
    case Quarantine(rua: Option[Seq[String]] = Option.empty)
    case Reject(rua: Option[Seq[String]] = Option.empty)

  object DmarcPolicy:
    def None(rua: String): DmarcPolicy.None = DmarcPolicy.None(Some(Seq(rua)))
    def None(rua: Seq[String]): DmarcPolicy.None = DmarcPolicy.None(Some(rua))
    def Quarantine(rua: String): DmarcPolicy.Quarantine = DmarcPolicy.Quarantine(Some(Seq(rua)))
    def Quarantine(rua: Seq[String]): DmarcPolicy.Quarantine = DmarcPolicy.Quarantine(Some(rua))
    def Reject(rua: String): DmarcPolicy.Reject = DmarcPolicy.Reject(Some(Seq(rua)))
    def Reject(rua: Seq[String]): DmarcPolicy.Reject = DmarcPolicy.Reject(Some(rua))

/** `web` selects the apex records, the host redirect, and Always Use HTTPS.
  * Extra CNAMEs stay DNS-only, except a `DnsZone.BUCKET` target, which is orange-cloud.
  * TTL `1` is Cloudflare automatic.
  * `DnsZone.BUCKET` (`c.storage.googleapis.com`) is a CNAME target for website buckets, not an apex mode.
  * A zone with bucket CNAMEs gets a Configuration Rule that sets Flexible SSL on those hosts,
  * because a GCS website bucket serves HTTP only. The zone SSL/TLS mode is Full.
  * `verifications` are extra apex TXT values. The library quotes them. Default empty.
  * `dmarc` overrides the path default: Workspace `p=none`, no mail `p=reject`, both with no `rua`.
  * Names with no mail also emit RFC 7505 null MX (`0 .`).
  * `DnsZone.GOOGLEHOSTED` remains an extra-CNAME target. It is not an apex `www` sentinel.
  */
final class DnsZone(
  val domain: String,
  web: Web,
  cnames: Seq[(String, String)] = Seq.empty,
  /** Already-quoted Cloudflare TXT value, including split chunks. The library writes these bytes unchanged. */
  dkim: Option[String] = None,
  /** Exact-path 301s, same Single Redirect ruleset as a host redirect (one per phase). */
  pathRedirects: Seq[DnsZone.PathRedirect] = Seq.empty,
  /** Extra apex TXT values, raw. The library quotes them the way it quotes SPF and DMARC.
    * Google Search Console domain verification is `google-site-verification=<token>`.
    * Empty leaves the zone unchanged. Each value is its own TXT on the apex name.
    * Its Pulumi name carries a stable suffix so it does not replace the SPF record.
    */
  verifications: Seq[String] = Seq.empty,
  /** Override DMARC. `None` keeps the path default. */
  dmarc: Option[DnsZone.DmarcPolicy] = None
)(using ctx: Context, cloudFlare: CloudFlare) extends WithResources:

  // Before Zone(), so a duplicate, reserved, or mixed-case extra CNAME label,
  // a duplicate verification id, a bad or duplicate path redirect, a path redirect on a
  // host this zone does not proxy, a bad alias or Google-origin redirect host, or a
  // mixed-case extra CNAME claim does not register the zone and then fail.
  // Host-redirect, bucket SSL, and path-redirect expression hosts are lowercased later.
  // Pulumi names keep this domain as given.
  Names.rejectDuplicateCnames(domain, cnames, dkim.isDefined)
  Names.rejectDuplicateVerifications(domain, verifications)
  Names.requirePathRedirects(
    domain,
    pathRedirects.map(redirect => (redirect.path, redirect.to, redirect.hosts)),
    web,
    cnames
  )
  // Alias and Google origin interpolate the redirect target into a quoted Cloudflare expression.
  Names.hostRedirectFor(domain, Web.www(web), Web.apexMode(web)).foreach { spec =>
    Hostname(spec.to)
  }
  private val cnameClaims = Names.CnameClaims(domain, cnames.map(_._1), dkim.isDefined)

  // pulumi import cloudflare:index/zone:Zone zone:<zone name> <zone id>
  private val zone: Output[Zone] = Zone(
    name = Names.zonePulumiName(domain),
    args = ZoneArgs(
      account = ZoneAccountArgs(id = cloudFlare.accountId),
      name = domain
    ),
    opts = ResourceOptions.cloudflare()
  )

  private val zoneId: Output[ResourceId] = zone.id

  // CognoMath previews with -Xss8m. Eight zones already overflow Besom Result.runM.
  // Another flatMap per record fails that preview before a diff is printed.
  //
  // registrationOrder is when these direct calls register. The returned Seq is Zone, then
  // that same registrationOrder. zone is only in the returned Seq: Zone(...) already ran
  // in the class body, during dnsZones(). Constructors still run in registrationOrder.
  override protected def build(): Seq[Output[?]] = {
    // Web selects the apex records, the host redirect, and Always Use HTTPS.
    // It registers nothing, so it is not a step in registrationOrder.
    val www: String = Web.www(web)
    val proxied: Boolean = Web.proxied(web)
    val alwaysUseHttps: Boolean = Web.alwaysUseHttps(web)
    val mode: ApexMode = Web.apexMode(web)

    // Called in registrationOrder. Constructors run then, not when the returned Seq is built.
    def outputs(step: ZoneStep): Seq[Output[?]] = step match
      case ZoneStep.Mail =>
        // see https://support.google.com/a/answer/16004259
        // old MX records:
        //  1 aspmx.l.google.com
        //  5 alt1.aspmx.l.google.com
        //  5 alt2.aspmx.l.google.com
        //  10 alt3.aspmx.l.google.com
        //  10 alt4.aspmx.l.google.com
        // verifications are further apex TXT records. They register in this step after the
        // mail records, on the Workspace path and on the refuse path. None: mail records only.
        Names.mailRecords(domain, dkim, verifications, dmarc).map { spec =>
          record(spec)
        }

      case ZoneStep.ExtraCnames =>
        val records: Seq[Output[?]] =
          for (name, target) <- this.cnames yield
            record(Names.extraCname(name, target))
        // Direct Ruleset call, same as Redirects. A new ZoneStep or a flatMap would
        // overflow CognoMath's -Xss8m preview.
        val bucketHosts: Seq[String] = Names.bucketCnameHosts(domain, this.cnames)
        if bucketHosts.isEmpty then records
        else records :+ bucketConfigRuleset(bucketHosts)

      case ZoneStep.ApexAndWww =>
        // 192.0.2.1 is TEST-NET-1; orange-cloud so Single Redirects can run.
        for spec <- Names.apexAndWwwRecords(domain, www, proxied = proxied, mode) yield
          record(spec)

      case ZoneStep.AlwaysHttps =>
        Seq(zoneSetting(
          Names.alwaysUseHttpsSettingId,
          Names.httpsSetting(alwaysUseHttps, mode)
        ))

      case ZoneStep.MinTls =>
        Seq(zoneSetting(Names.minTlsSettingId, Names.minTlsValue))

      case ZoneStep.Ssl =>
        Seq(zoneSetting(Names.sslSettingId, Names.sslValue))

      case ZoneStep.Dnssec =>
        Seq(ZoneDnssec(
          name = Names.zoneDnssecPulumiName(domain),
          args = ZoneDnssecArgs(zoneId = zoneId, status = Names.dnssecStatus),
          opts = ResourceOptions.cloudflare()
        ))

      case ZoneStep.Caa =>
        Names.caaPairs.map { (tag, ca) =>
          caaRecord(tag, ca)
        }

      case ZoneStep.Redirects =>
        val hostRedirect: Option[(RulesetRuleArgs, String)] =
          Names.hostRedirectFor(domain, www, mode).map { spec =>
            (redirectRule(spec.hosts, spec.to), Names.hostRulesetDescription(domain, spec.to))
          }
        val pathRules: Seq[RulesetRuleArgs] = pathRedirects.map(pathRedirectRule)
        val redirectRules: Seq[RulesetRuleArgs] =
          Names.redirectRulesInOrder(pathRules, hostRedirect.map(_._1))
        if redirectRules.isEmpty then Seq.empty
        else
          val description: String =
            Names.rulesetDescription(
              hostRedirect.map(_._2),
              Option.when(pathRules.nonEmpty)(Names.pathRulesetDescription(domain))
            )
          Seq(redirectRuleset(redirectRules, description))

    val constructed: Map[ZoneStep, Seq[Output[?]]] =
      Names.registrationOrder.map(step => step -> outputs(step)).toMap

    Seq(zone) ++ Names.registrationOrder.flatMap(constructed)
  }

  private def redirectRule(
    description: String,
    expression: String,
    targetUrl: RulesetRuleActionParametersFromValueTargetUrlArgs
  ): RulesetRuleArgs = RulesetRuleArgs(
    action = "redirect",
    description = description,
    expression = expression,
    actionParameters = RulesetRuleActionParametersArgs(
      fromValue = RulesetRuleActionParametersFromValueArgs(
        preserveQueryString = Names.redirectPreserveQueryString,
        statusCode = Names.redirectStatusCode,
        targetUrl = targetUrl
      )
    )
  )

  private def redirectRuleset(rules: Seq[RulesetRuleArgs], description: String): Output[Ruleset] = Ruleset(
    name = Names.rulesetPulumiName(domain),
    args = RulesetArgs(
      // Zone entrypoint for this phase is named "default"; renaming ForceNew's the
      // resource and Cloudflare then 400s (only one ruleset per phase).
      name = Names.rulesetEntrypointName,
      description = description,
      kind = Names.rulesetKind,
      zoneId = zoneId,
      phase = Names.rulesetPhase,
      rules = rules
    ),
    ResourceOptions.cloudflare(Names.ignoreRulesetName)
  )

  private def bucketConfigRuleset(hosts: Seq[String]): Output[Ruleset] = Ruleset(
    name = Names.configRulesetPulumiName(domain),
    args = RulesetArgs(
      name = Names.rulesetEntrypointName,
      description = Names.configRulesetDescription(domain),
      kind = Names.rulesetKind,
      zoneId = zoneId,
      phase = Names.configRulesetPhase,
      rules = hosts.map(bucketSslRule)
    ),
    ResourceOptions.cloudflare(Names.ignoreRulesetName)
  )

  private def bucketSslRule(host: String): RulesetRuleArgs = RulesetRuleArgs(
    action = Names.configRuleAction,
    description = Names.bucketSslRuleDescription(host),
    expression = Names.hostMatchExpression(Seq(host)),
    actionParameters = RulesetRuleActionParametersArgs(
      ssl = Names.bucketSslMode
    )
  )

  private def pathRedirectRule(redirect: DnsZone.PathRedirect): RulesetRuleArgs =
    val hosts = Names.requirePathRedirect(domain, redirect.path, redirect.to, redirect.hosts)
    val to = Names.requireAbsoluteUrl(redirect.to)
    redirectRule(
      Names.pathRuleDescription(redirect.path, to),
      Names.pathMatchExpression(hosts, redirect.path),
      RulesetRuleActionParametersFromValueTargetUrlArgs(value = to)
    )

  private def redirectRule(hosts: Seq[String], to: String): RulesetRuleArgs =
    redirectRule(
      Names.hostRuleDescription(hosts, to),
      Names.hostMatchExpression(hosts),
      RulesetRuleActionParametersFromValueTargetUrlArgs(
        expression = Names.hostRedirectTargetExpression(to)
      )
    )

  private def zoneSetting(settingId: String, value: String): Output[ZoneSetting] =
    ZoneSetting(
      name = Names.zoneSettingPulumiName(domain, settingId),
      args = ZoneSettingArgs(
        zoneId = zoneId,
        settingId = settingId,
        value = JsString(value)
      ),
      opts = ResourceOptions.cloudflare()
    )

  private def caaRecord(tag: String, ca: String): Output[DnsRecord] =
    DnsRecord(
      name = Names.caaPulumiName(domain, tag, ca),
      args = DnsRecordArgs(
        zoneId = zoneId,
        `type` = "CAA",
        name = Names.caaDnsName,
        data = DnsRecordDataArgs(flags = JsNumber(Names.caaFlags), tag = tag, value = ca),
        ttl = Names.cloudflareAutomaticTtl
      ),
      opts = ResourceOptions.cloudflare()
    )

  private[besom] def checkProxiedCname(host: String): Unit =
    cnameClaims.check(host)

  /** Orange-cloud CNAME. Constructor `cnames` stay DNS-only, except `DnsZone.BUCKET`.
    * `target` is an Output because a tunnel CNAME is `<uuid>.cfargotunnel.com`.
    * TTL is Cloudflare automatic. The caller includes this Output in its resources.
    */
  def proxiedCname(host: String, target: Output[String]): Output[DnsRecord] =
    cnameClaims.claim(host)
    DnsRecord(
      name = Names.dnsRecordPulumiName(domain, "CNAME", host),
      args = DnsRecordArgs(
        zoneId = zoneId,
        `type` = "CNAME",
        name = host,
        content = target,
        proxied = true,
        ttl = Names.cloudflareAutomaticTtl
      ),
      opts = ResourceOptions.cloudflare()
    )

  private def record(spec: Names.RecordSpec): Output[DnsRecord] =
    record(
      spec.typ,
      spec.name,
      spec.content,
      proxied = spec.proxied,
      priority = spec.priority,
      replaceCname = spec.replaceCname,
      pulumiSuffix = spec.pulumiSuffix,
      pulumiAlias = spec.pulumiAlias
    )

  private def record(
    typ: String,
    name: String,
    content: String,
    proxied: Boolean = false,
    priority: Option[Double] = None,
    replaceCname: Boolean = false,
    pulumiSuffix: Option[String] = None,
    pulumiAlias: Option[String] = None
  ): Output[DnsRecord] =
    val args: DnsRecordArgs = DnsRecordArgs(
      zoneId = zoneId,
      `type` = typ,
      name = name,
      content = content,
      proxied = proxied,
      ttl = Names.cloudflareAutomaticTtl,
      priority = priority
    )
    // replaceCname carries deleteBeforeReplace: a CNAME becomes an A. Google-origin www
    // is replaceCname = false. An apex TXT alias adopts the old logical name and does not
    // delete before replace. dnsRecordChoice returns the name arm and the options kind.
    // The hoisted match maps that kind to ResourceOptions. Each name arm calls its own
    // inline name and passes opts. Besom rejects a shared call as a resource name.
    // pulumiSuffix is the extra apex TXT. It is not replaceCname. The unsuffixed name would
    // collide with SPF, so the Plain arm stays on the 3-arg dnsRecordPulumiName.
    val choice = Names.dnsRecordChoice(domain, name, replaceCname, pulumiSuffix, pulumiAlias)
    val opts = choice.options match
      case DnsRecordOptionsKind.ReplaceCnameOptions(aliasName) =>
        ResourceOptions.cloudflareReplaceCname(aliasName)
      case DnsRecordOptionsKind.AliasOptions(aliasName) =>
        ResourceOptions.cloudflareAlias(aliasName)
      case DnsRecordOptionsKind.PlainOptions =>
        ResourceOptions.cloudflare()
    choice.arm match
      case DnsRecordNameArm.ReplaceCname =>
        DnsRecord(
          name = Names.replaceCnamePulumiName(domain, name),
          args = args,
          opts = opts
        )
      case DnsRecordNameArm.Suffixed(suffix) =>
        DnsRecord(
          name = Names.dnsRecordPulumiName(domain, typ, name, suffix),
          args = args,
          opts = opts
        )
      case DnsRecordNameArm.Plain =>
        DnsRecord(
          name = Names.dnsRecordPulumiName(domain, typ, name),
          args = args,
          opts = opts
        )
