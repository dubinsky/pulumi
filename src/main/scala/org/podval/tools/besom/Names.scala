package org.podval.tools.besom

// Pulumi logical names and DNS strings. Callers invoke these from the current
// Output position. A new flatMap is not required, and Besom types stay out so tests can lock the text.
private[besom] object Names:
  val googleHostedCname: String = "ghs.googlehosted.com"
  val bucketCname: String = "c.storage.googleapis.com"

  // Apex DNS name. SPF, verification TXT, MX, and CAA all use this.
  // SPF and verification TXT used to send the zone domain. Their Pulumi names changed,
  // and legacyApexTxtPulumiName is the alias that adopts the old resources.
  val apexDnsName: String = "@"
  val mxDnsName: String = apexDnsName
  val caaDnsName: String = apexDnsName
  val dkimDnsName: String = "google._domainkey"
  val dmarcDnsName: String = "_dmarc"

  // inline so Besom sees a string interpolation at the resource `name` argument. A plain call is rejected.
  inline def zonePulumiName(domain: String): String = s"zone:$domain"

  inline def zoneSettingPulumiName(domain: String, settingId: String): String =
    s"zoneSetting:$domain:$settingId"

  inline def zoneDnssecPulumiName(domain: String): String = s"zoneDnssec:$domain"

  inline def caaPulumiName(domain: String, tag: String, ca: String): String =
    s"dnsRecord:$domain-CAA-$tag-$ca"

  inline def dnsRecordPulumiName(domain: String, typ: String, name: String): String =
    s"dnsRecord:$domain-$typ-$name"

  // Second record that shares type and DNS name. Apex verification TXT uses this,
  // so SPF keeps the 3-arg name dnsRecord:<zone>-TXT-@.
  inline def dnsRecordPulumiName(domain: String, typ: String, name: String, suffix: String): String =
    s"dnsRecord:$domain-$typ-$name-$suffix"

  inline def replaceCnamePulumiName(domain: String, name: String): String =
    s"dnsRecord:$domain-A-$name"

  inline def replaceCnameAlias(domain: String, name: String): String =
    s"dnsRecord:$domain-CNAME-$name"

  inline def rulesetPulumiName(domain: String): String = s"ruleset:$domain"
  inline def configRulesetPulumiName(domain: String): String = s"configRuleset:$domain"
  val rulesetEntrypointName: String = "default"
  val rulesetPhase: String = "http_request_dynamic_redirect"
  val configRulesetPhase: String = "http_config_settings"
  val rulesetKind: String = "zone"
  val configRuleAction: String = "set_config"
  val bucketSslMode: String = "flexible"

  val ignoreInitialGroupConfig: String = "initialGroupConfig"
  val ignoreCreateIgnoreAlreadyExists: String = "createIgnoreAlreadyExists"
  val ignoreRulesetName: String = "name"

  val redirectStatusCode: Int = 301
  val redirectPreserveQueryString: Boolean = true

  def hostMatchExpression(hosts: Seq[String]): String =
    hosts.map(host => s"""(http.host eq "$host")""").mkString(" or ")

  def hostRedirectTargetExpression(to: String): String =
    s"""concat("https://$to", http.request.uri.path)"""

  // Host disjunction is parenthesized. In the rules language `and` binds tighter than `or`.
  def pathMatchExpression(hosts: Seq[String], path: String): String =
    s"""(${hostMatchExpression(hosts)}) and (http.request.uri.path eq "$path")"""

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

  def apexMode(alias: Boolean, www: String): ApexMode =
    if alias then ApexMode.Alias
    else if www == googleHostedCname then ApexMode.GoogleOrigin
    else ApexMode.Ordinary

  final case class RecordSpec(
    typ: String,
    name: String,
    content: String,
    proxied: Boolean,
    replaceCname: Boolean,
    priority: Option[Double] = None,
    // Extra apex TXT only. None keeps dnsRecord:<zone>-<type>-<name>, which SPF already uses.
    pulumiSuffix: Option[String] = None,
    // Previous logical name, when this record's Pulumi name changed. None means no alias.
    pulumiAlias: Option[String] = None
  ) derives CanEqual

  private val orangeCloudA: String = "192.0.2.1"

  def apexAndWwwRecords(domain: String, www: String, proxied: Boolean, mode: ApexMode): Seq[RecordSpec] =
    mode match
      case ApexMode.Alias =>
        Seq(
          RecordSpec("A", "@", orangeCloudA, proxied = true, replaceCname = true),
          RecordSpec("A", "www", orangeCloudA, proxied = true, replaceCname = true)
        )
      case ApexMode.GoogleOrigin =>
        Seq(
          RecordSpec("A", "@", orangeCloudA, proxied = true, replaceCname = true),
          RecordSpec("CNAME", "www", www, proxied = false, replaceCname = false)
        )
      case ApexMode.Ordinary =>
        Seq(
          RecordSpec("CNAME", "@", s"www.$domain", proxied = proxied, replaceCname = false),
          RecordSpec("CNAME", "www", www, proxied = proxied, replaceCname = false)
        )

  // Extra CNAMEs stay DNS-only, except a BUCKET target, which is orange-cloud.
  // A GOOGLEHOSTED or BUCKET target does not select an apex mode.
  def extraCname(name: String, target: String): RecordSpec =
    RecordSpec("CNAME", name, target, proxied = target == bucketCname, replaceCname = false)

  // Declaration order. Empty when the zone has no website-bucket CNAME.
  def bucketCnameLabels(cnames: Seq[(String, String)]): Seq[String] =
    cnames.collect { case (label, target) if target == bucketCname => label }

  // Extra CNAME labels are relative. Configuration-rule http.host is the FQDN.
  def bucketCnameHost(domain: String, label: String): String =
    s"$label.$domain"

  def bucketCnameHosts(domain: String, cnames: Seq[(String, String)]): Seq[String] =
    bucketCnameLabels(cnames).map(label => bucketCnameHost(domain, label))

  def bucketSslRuleDescription(host: String): String =
    s"$host Flexible SSL"

  def configRulesetDescription(domain: String): String =
    s"$domain bucket website SSL"

  final case class HostRedirect(hosts: Seq[String], to: String) derives CanEqual

  def hostRedirectFor(domain: String, www: String, mode: ApexMode): Option[HostRedirect] =
    mode match
      case ApexMode.Alias => Some(HostRedirect(Seq(domain, s"www.$domain"), www))
      case ApexMode.GoogleOrigin => Some(HostRedirect(Seq(domain), s"www.$domain"))
      case ApexMode.Ordinary => None

  // Alias and Google origin are "on". An ordinary zone is "on" only when alwaysUseHttps is set.
  // Ordinary without that flag is "off". Omitting the setting left a previous "on" in place.
  def httpsSetting(
    alwaysUseHttps: Boolean,
    mode: ApexMode
  ): String =
    if alwaysUseHttps || mode != ApexMode.Ordinary then "on" else "off"

  // When the direct Resource(...) calls inside DnsZone.resources register.
  // Zone is not here. It registered when the DnsZone was constructed, during dnsZones().
  // ExtraCnames may also register the bucket Flexible SSL ruleset.
  // Redirects is the redirect ruleset; it registers last. The Seq `resources` returns is
  // Zone, then this sequence.
  // Verification TXT records register inside Mail, so this sequence does not grow for them.
  val registrationOrder: Seq[ZoneStep] = Seq(
    ZoneStep.Mail,
    ZoneStep.ExtraCnames,
    ZoneStep.ApexAndWww,
    ZoneStep.AlwaysHttps,
    ZoneStep.MinTls,
    ZoneStep.Ssl,
    ZoneStep.Dnssec,
    ZoneStep.Caa,
    ZoneStep.Redirects
  )

  // Previous Seq DnsZone.resources returned to Stack. DnsZone now returns Zone, then
  // registrationOrder. Keep this sequence until a live preview of that return order is empty.
  // Constructing in this order would register the children at the wrong time,
  // even when the Seq handed to Stack is this one.
  val returnedOrder: Seq[ZoneStep] = Seq(
    ZoneStep.Zone,
    ZoneStep.MinTls,
    ZoneStep.Ssl,
    ZoneStep.Dnssec,
    ZoneStep.AlwaysHttps,
    ZoneStep.ExtraCnames,
    ZoneStep.ApexAndWww,
    ZoneStep.Redirects,
    ZoneStep.Mail,
    ZoneStep.Caa
  )

  // Zone is not a registration step. DnsZone's match calls this so the throw is testable
  // without a Context. The message names when the zone resource actually registers.
  def zoneRegistersInClassBody: Nothing =
    throw IllegalStateException(
      "zone registers in the DnsZone class body, during dnsZones(), before resources runs"
    )

  // Cloudflare stores TXT content with the surrounding quotes.
  // SPF and DMARC use this. Verification callers pass the raw value and this wraps it.
  // DKIM is the exception: the caller already included the quotes.
  def quoteTxt(value: String): String = "\"" + value + "\""

  // Identity of an extra apex TXT. First 8 hex chars of SHA-256 over the raw UTF-8 value,
  // not the quoted content. The same value is the same resource; callers pass distinct values.
  // SPF stays on dnsRecord:<zone>-TXT-@. This id is the suffix that avoids that name.
  def verificationId(value: String): String =
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))
    bytes.take(4).map(b => "%02x".format(b & 0xff)).mkString

  private val spfRefuse: String = quoteTxt("v=spf1 -all")
  private val spfGoogle: String = quoteTxt("v=spf1 include:_spf.google.com ~all")
  private val mxTarget: String = "smtp.google.com"
  // RFC 7505: MX 0 . tells receivers the domain does not accept mail.
  private val nullMxTarget: String = "."
  private val nullMxPriority: Double = 0

  def defaultDmarcPolicy(dkim: Boolean): DnsZone.DmarcPolicy =
    if dkim then DnsZone.DmarcPolicy.None() else DnsZone.DmarcPolicy.Reject()

  def dmarcTxt(policy: DnsZone.DmarcPolicy): String =
    val (disposition, rua) = policy match
      case DnsZone.DmarcPolicy.None(rua) => "none" -> rua
      case DnsZone.DmarcPolicy.Quarantine(rua) => "quarantine" -> rua
      case DnsZone.DmarcPolicy.Reject(rua) => "reject" -> rua
    val body = rua match
      case Some(mailbox) =>
        if mailbox.isEmpty then
          throw IllegalArgumentException("DMARC rua mailbox is empty")
        s"v=DMARC1; p=$disposition; rua=mailto:$mailbox"
      case None =>
        s"v=DMARC1; p=$disposition"
    quoteTxt(body)

  // No Workspace mail: refuse spoofing on unused names, and publish null MX.
  // Some DKIM: the caller's TXT, quotes included, is not wrapped again.
  // dmarc None keeps the path default. A caller policy replaces that default on either path.
  // verifications are raw apex TXT values. An empty list returns the mail records alone.
  // They are appended on both paths. The suffix keeps each one off the SPF Pulumi name.
  def mailRecords(
    domain: String,
    dkim: Option[String],
    verifications: Seq[String] = Seq.empty,
    dmarc: Option[DnsZone.DmarcPolicy] = None
  ): Seq[RecordSpec] =
    val spfAlias = Some(legacyApexTxtPulumiName(domain))
    val dmarcContent = dmarcTxt(dmarc.getOrElse(defaultDmarcPolicy(dkim.isDefined)))
    val mail: Seq[RecordSpec] = dkim.fold(
      Seq(
        RecordSpec(
          "TXT", apexDnsName, spfRefuse, proxied = false, replaceCname = false, pulumiAlias = spfAlias
        ),
        RecordSpec(
          "MX", mxDnsName, nullMxTarget, proxied = false, replaceCname = false, priority = Some(nullMxPriority)
        ),
        RecordSpec("TXT", dmarcDnsName, dmarcContent, proxied = false, replaceCname = false)
      )
    )(content => Seq(
      RecordSpec(
        "TXT", apexDnsName, spfGoogle, proxied = false, replaceCname = false, pulumiAlias = spfAlias
      ),
      RecordSpec("TXT", dkimDnsName, content, proxied = false, replaceCname = false),
      RecordSpec("MX", mxDnsName, mxTarget, proxied = false, replaceCname = false, priority = Some(1)),
      RecordSpec("TXT", dmarcDnsName, dmarcContent, proxied = false, replaceCname = false)
    ))
    if verifications.isEmpty then mail
    else mail ++ verifications.map(verificationRecord(domain, _))

  private def verificationRecord(domain: String, value: String): RecordSpec =
    val id = verificationId(value)
    RecordSpec(
      "TXT",
      apexDnsName,
      quoteTxt(value),
      proxied = false,
      replaceCname = false,
      pulumiSuffix = Some(id),
      pulumiAlias = Some(legacyApexTxtPulumiName(domain, id))
    )

  // Logical name of an apex TXT from when its DNS name was the zone domain.
  // SPF is dnsRecord:<zone>-TXT-<zone>. A verification adds -<id>.
  // The resource name is now dnsRecord:<zone>-TXT-@[-<id>]. Keep this until every stack
  // has applied the alias. Deleting it in the same change replaces the records.
  def legacyApexTxtPulumiName(domain: String): String =
    dnsRecordPulumiName(domain, "TXT", domain)

  def legacyApexTxtPulumiName(domain: String, suffix: String): String =
    dnsRecordPulumiName(domain, "TXT", domain, suffix)

  val alwaysUseHttpsSettingId: String = "always_use_https"
  val minTlsSettingId: String = "min_tls_version"
  val minTlsValue: String = "1.2"
  // Zone SSL/TLS encryption mode. Full encrypts Cloudflare to the origin and does not
  // require a publicly trusted origin certificate. Strict would. Bucket website hosts
  // still override this to Flexible: a GCS website bucket serves HTTP only.
  val sslSettingId: String = "ssl"
  val sslValue: String = "full"
  val dnssecStatus: String = "active"
  val caaFlags: Int = 0
  // Cloudflare automatic TTL. CAA passes this Int. record widens it to Double, as `ttl = 1` did.
  val cloudflareAutomaticTtl: Int = 1

  def caaPairs: Seq[(String, String)] =
    for
      tag <- Seq("issue", "issuewild")
      ca <- Seq("pki.goog", "letsencrypt.org")
    yield tag -> ca

  def pathRulesetDescription(domain: String): String = s"$domain path redirects"

  // Host note, then path note. The rules themselves are path, then host.
  def rulesetDescription(hostNote: Option[String], pathNote: Option[String]): String =
    (hostNote.toSeq ++ pathNote.toSeq).mkString("; ")

  def redirectRulesInOrder[A](pathRules: Seq[A], hostRule: Option[A]): Seq[A] =
    pathRules ++ hostRule.toSeq

  inline def serviceAccountPulumiName(id: String, projectId: String): String =
    s"serviceAccount:$id@$projectId"

  // Provider member string for an Account. IAM registration passes principal.principalMember and does not call this.
  // The key id is the Pulumi name, not this string.
  def serviceAccountMemberName(id: String, projectId: String): String =
    s"serviceAccount:$id@$projectId.iam.gserviceaccount.com"

  inline def serviceAccountKeyAdminName(id: String, label: String): String =
    s"$id/keyAdmin:$label"

  inline def serviceAccountKeyName(id: String): String =
    s"$id-key"

  inline def projectPulumiName(id: String): String = s"project:$id"

  inline def projectServiceName(projectId: String, service: String): String =
    s"project:$projectId/service:$service"

  inline def organizationIamName(principalResourceName: String, role: String): String =
    s"$principalResourceName/role:$role"

  inline def projectIamName(projectId: String, principalResourceName: String, role: String): String =
    s"project:$projectId/$principalResourceName/role:$role"

  inline def bucketIamName(bucketName: String, principalResourceName: String, role: String): String =
    s"$bucketName/$principalResourceName/role:$role"

  // OrganizationIam, ProjectIam, and BucketIam prepend roles/. Callers pass unprefixed ids.
  // ServiceAccountKey passes a full roles/… string and does not call this.
  def iamRole(role: String): String = s"roles/$role"

  // Google-managed agent service-<projectNumber>@gcp-sa-<service>.iam.gserviceaccount.com.
  // The ProjectIam name segment is this member, suffix included. Account's Pulumi name drops it.
  def serviceAgentEmail(projectNumber: String, service: String): String =
    s"service-$projectNumber@gcp-sa-$service.iam.gserviceaccount.com"

  def serviceAgentMember(projectNumber: String, service: String): String =
    s"serviceAccount:${serviceAgentEmail(projectNumber, service)}"

  def mailbox(localPart: String, domain: String): String = s"$localPart@$domain"

  inline def groupPulumiName(groupEmail: String): String = s"group:$groupEmail"

  inline def groupMembershipName(groupEmail: String, userResourceName: String): String =
    s"group:$groupEmail/$userResourceName"

  // MEMBER, plus OWNER and MANAGER when those flags are set. Group maps each name to a role arg.
  def groupMembershipRoles(owner: Boolean, manager: Boolean): List[String] =
    List("MEMBER") ++
      (if owner then List("OWNER") else Nil) ++
      (if manager then List("MANAGER") else Nil)

  val objectViewerRole: String = "storage.objectViewer"
  val objectAdminRole: String = "storage.objectAdmin"

  val publicAccessPreventionInherited: String = "inherited"
  val publicAccessPreventionEnforced: String = "enforced"

  // Public website buckets inherit so the allUsers objectViewer binding can take effect.
  // Private buckets enforce, so a later allUsers grant cannot make them public.
  def publicAccessPrevention(isPublic: Boolean): String =
    if isPublic then publicAccessPreventionInherited else publicAccessPreventionEnforced

  def userResourceName(localPart: String, domain: String): String =
    s"user:${mailbox(localPart, domain)}"

  // gcp:project and the program's infra project id are the same string. The key name uses the
  // program argument, outside any flatMap. This check fails the run when the config disagrees.
  def requireInfraProjectId(configured: String, infraProjectId: String): String =
    if configured != infraProjectId then
      throw IllegalArgumentException(
        s"gcp:project is '$configured' but this program's infra project id is '$infraProjectId'"
      )
    infraProjectId

  // @ and www are the apex records. An extra CNAME on either label shares their Pulumi name,
  // or the replaceCname alias of an A record. Duplicate labels share one Pulumi name.
  // _dmarc is a mail TXT on every zone. google._domainkey is a mail TXT when dkim is set.
  // A CNAME cannot share that name. Labels are lowercase: DNS is case-insensitive, and the
  // records this zone writes are lowercase. A mixed-case label is rejected, not rewritten.
  // Verification ids are the 8-hex suffix. The same id is the same TXT resource.
  def rejectDuplicateCnames(domain: String, cnames: Seq[(String, String)], dkim: Boolean): Unit =
    val labels = cnames.map(_._1)
    labels.foreach(rejectMixedCaseLabel(domain, _))
    val duplicated = labels.diff(labels.distinct).distinct
    if duplicated.nonEmpty then
      throw IllegalArgumentException(
        s"duplicate CNAME label ${duplicated.mkString(", ")} in zone $domain"
      )
    val reservedApex = labels.distinct.filter(label => label == apexDnsName || label == "www")
    if reservedApex.nonEmpty then
      throw IllegalArgumentException(
        s"CNAME label ${reservedApex.mkString(", ")} is already used by the apex records in zone $domain"
      )
    val reservedMail = labels.distinct.filter(mailCnameLabels(dkim).contains)
    if reservedMail.nonEmpty then
      throw IllegalArgumentException(
        s"CNAME label ${reservedMail.mkString(", ")} is already used by the mail records in zone $domain"
      )

  // _dmarc always. google._domainkey when the zone writes the DKIM TXT.
  def mailCnameLabels(dkim: Boolean): Set[String] =
    val dmarc = Set(dmarcDnsName)
    if dkim then dmarc + dkimDnsName else dmarc

  private def rejectMixedCaseLabel(domain: String, label: String): Unit =
    if label != label.toLowerCase(java.util.Locale.ROOT) then
      throw IllegalArgumentException(s"CNAME label $label is not lowercase in zone $domain")

  def rejectDuplicateVerifications(domain: String, verifications: Seq[String]): Unit =
    val ids = verifications.map(verificationId)
    val duplicated = ids.diff(ids.distinct).distinct
    if duplicated.nonEmpty then
      throw IllegalArgumentException(
        s"duplicate verification id ${duplicated.mkString(", ")} in zone $domain"
      )

  // Taken labels start as @, www, the mail labels this zone creates, and the extra CNAMEs.
  // proxiedCname claims the next host. A second claim of the same label is the same Pulumi name.
  final class CnameClaims(domain: String, extra: Seq[String], dkim: Boolean):
    extra.foreach(rejectMixedCaseLabel(domain, _))
    private var taken: Set[String] = Set(apexDnsName, "www") ++ mailCnameLabels(dkim) ++ extra
    def claim(host: String): Unit =
      rejectMixedCaseLabel(domain, host)
      if taken.contains(host) then
        throw IllegalArgumentException(
          s"proxied CNAME label $host is already used in zone $domain"
        )
      taken = taken + host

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

  def remoteTunnelIngress(hostname: String, service: String): Seq[TunnelIngressRule] =
    Seq(
      TunnelIngressRule(Some(hostname), service, Some(hostname)),
      TunnelIngressRule(None, tunnelCatchAllService, None)
    )

  // `gramps.podval.org` in zone `podval.org` is the record name `gramps`.
  def dnsLabel(hostname: String, zoneDomain: String): String =
    val suffix = "." + zoneDomain
    if hostname == zoneDomain then "@"
    else if hostname.endsWith(suffix) then hostname.stripSuffix(suffix)
    else throw IllegalArgumentException(s"$hostname is not in zone $zoneDomain")

  inline def tunnelPulumiName(name: String): String = s"tunnel:$name"
  inline def tunnelConfigPulumiName(name: String): String = s"tunnelConfig:$name"
  inline def tunnelSecretPulumiName(name: String): String = s"tunnelSecret:$name"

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

  val accessSessionDuration: String = "24h"
  val selfHostedAccessType: String = "self_hosted"
  val accessAllowDecision: String = "allow"
  val accessAllowPolicyName: String = "allow-emails"
  val accessPolicyPrecedence: Int = 1
  val accessAutoRedirectToIdentity: Boolean = true
  val accessPublicDestinationType: String = "public"
  val googleIdentityProviderType: String = "google"

  inline def accessApplicationPulumiName(name: String): String = s"accessApplication:$name"
  inline def accessIdentityProviderPulumiName(name: String): String = s"accessIdentityProvider:$name"

  // Team host is `podvalorg.cloudflareaccess.com`. The path is Cloudflare's, not the app's.
  def cloudflareAccessCallback(teamHost: String): String =
    s"https://$teamHost/cdn-cgi/access/callback"

  // Include rules are OR. One email per rule, order kept. Empty fails closed.
  def requireAllowedEmails(emails: Seq[String]): Seq[String] =
    if emails.isEmpty then
      throw IllegalArgumentException("allowed email list is empty")
    emails.foreach { email =>
      val bad =
        email != email.trim ||
        email.exists(_.isWhitespace) ||
        !email.contains('@') ||
        email.startsWith("@") ||
        email.endsWith("@")
      if bad then
        throw IllegalArgumentException(s"allowed email is not an address: $email")
    }
    emails

  // Pulumi config namespace googleOAuth. One name per Google OAuth web client.
  // Keys are `<name>ClientId` and `<name>ClientSecret`, set with
  // `pulumi config set --secret googleOAuth:<name>ClientId`.
  // Inline so Config sees a constant. NonEmptyString rejects a runtime val, as CustomResourceOptions does.
  inline val googleOAuthNamespace = "googleOAuth"

  def googleOAuthClientIdKey(name: String): String =
    s"${requireGoogleOAuthClientName(name)}ClientId"

  def googleOAuthClientSecretKey(name: String): String =
    s"${requireGoogleOAuthClientName(name)}ClientSecret"

  def googleOAuthFullKey(key: String): String =
    s"$googleOAuthNamespace:$key"

  // fullKey is `googleOAuth:<name>ClientId` (or ClientSecret).
  def googleOAuthMissingSecret(fullKey: String): String =
    s"Missing required secret configuration '$fullKey'. Set it with `pulumi config set --secret $fullKey`."

  private def requireGoogleOAuthClientName(name: String): String =
    if name.isBlank then
      throw IllegalArgumentException("Google OAuth client name is empty")
    name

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
