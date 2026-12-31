package org.podval.tools.besom

// Zone DNS records, mail, and CNAME claims.
private[besom] object ZoneRecords:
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

  // Record is the parsed DNS record. RecordSpec remains as the type name tests already lock.
  type RecordSpec = Record

  private val orangeCloudA: String = "192.0.2.1"

  def apexAndWwwRecords(domain: String, www: String, proxied: Boolean, mode: ApexMode): Seq[Record] =
    mode match
      case ApexMode.Alias =>
        Seq(
          Record.A("@", orangeCloudA, orangeCloud = true, replace = true),
          Record.A("www", orangeCloudA, orangeCloud = true, replace = true)
        )
      case ApexMode.GoogleOrigin =>
        Seq(
          Record.A("@", orangeCloudA, orangeCloud = true, replace = true),
          Record.Cname("www", www, orangeCloud = false)
        )
      case ApexMode.Ordinary =>
        Seq(
          Record.Cname("@", s"www.$domain", orangeCloud = proxied),
          Record.Cname("www", www, orangeCloud = proxied)
        )

  // Extra CNAMEs stay DNS-only, except a BUCKET target, which is orange-cloud.
  // A GOOGLEHOSTED or BUCKET target does not select an apex mode.
  def extraCname(name: String, target: String): Record =
    Record.Cname(name, target, orangeCloud = target == bucketCname)

  // Declaration order. Empty when the zone has no website-bucket CNAME.
  def bucketCnameLabels(cnames: Seq[(String, String)]): Seq[String] =
    cnames.collect { case (label, target) if target == bucketCname => label }

  // Extra CNAME labels are relative. Configuration-rule http.host is the FQDN.
  // Lowercase the expression host only. The zone domain stays as given in Pulumi names.
  def bucketCnameHost(domain: String, label: String): String =
    s"$label.$domain".toLowerCase(java.util.Locale.ROOT)

  def bucketCnameHosts(domain: String, cnames: Seq[(String, String)]): Seq[String] =
    bucketCnameLabels(cnames).map(label => bucketCnameHost(domain, label))

  // Path redirects run only on hosts this zone proxies. Do not use Web.proxied:
  // that flag is false for GoogleSites and Alias, while those modes still proxy records.
  // Alias proxies @ and www. GoogleSites proxies @ only. GitHubPages proxies both only
  // when proxied=true. Extra CNAMEs are proxied only when the target is BUCKET.
  // A later proxiedCname is not in this set.
  def proxiedPathRedirectHosts(
    domain: String,
    web: Web,
    cnames: Seq[(String, String)]
  ): Set[String] =
    val apex = domain.toLowerCase(java.util.Locale.ROOT)
    val www = s"www.$domain".toLowerCase(java.util.Locale.ROOT)
    val apexAndWww = web match
      case Web.Alias(_) => Seq(apex, www)
      case Web.GoogleSites => Seq(apex)
      case Web.GitHubPages(_, proxied, _) =>
        if proxied then Seq(apex, www) else Seq.empty
    (apexAndWww ++ bucketCnameHosts(domain, cnames)).toSet

  def bucketSslRuleDescription(host: String): String =
    s"$host Flexible SSL"

  def configRulesetDescription(domain: String): String =
    s"$domain bucket website SSL"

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

  // Cloudflare stores TXT content with the surrounding quotes.
  // SPF and DMARC use this. Verification callers pass the raw value and this wraps it.
  // DKIM is the exception: the caller already included the quotes.
  def quoteTxt(value: String): String = TxtValue.quoted(value)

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
      case None => s"v=DMARC1; p=$disposition"
      case Some(values) =>
        val mailboxes = requireDmarcMailboxes(values)
        s"v=DMARC1; p=$disposition; rua=${mailboxes.map(mailbox => s"mailto:$mailbox").mkString(",")}"
    quoteTxt(body)

  // One or more mailboxes. The library writes mailto: and joins them with commas.
  // mailto: is rejected case-insensitively: the caller passes the mailbox, not the URI.
  // Duplicate mailboxes are compared case-insensitively.
  def requireDmarcMailboxes(mailboxes: Seq[String]): Seq[String] =
    if mailboxes.isEmpty then
      throw IllegalArgumentException("DMARC rua mailbox list is empty")
    mailboxes.foreach(requireDmarcMailbox)
    mailboxes.foldLeft(Set.empty[String]) { (seen, mailbox) =>
      val key = mailbox.toLowerCase(java.util.Locale.ROOT)
      if seen.contains(key) then
        throw IllegalArgumentException(s"duplicate DMARC rua mailbox $mailbox")
      seen + key
    }
    mailboxes

  def requireDmarcMailbox(mailbox: String): Unit =
    if mailbox.isEmpty then
      throw IllegalArgumentException("DMARC rua mailbox is empty")
    val lower = mailbox.toLowerCase(java.util.Locale.ROOT)
    val bad =
      mailbox != mailbox.trim ||
      mailbox.exists(_.isWhitespace) ||
      !mailbox.contains('@') ||
      mailbox.startsWith("@") ||
      mailbox.endsWith("@") ||
      lower.startsWith("mailto:") ||
      mailbox.contains(',') ||
      mailbox.contains('!') ||
      mailbox.contains(';')
    if bad then
      throw IllegalArgumentException(s"DMARC rua mailbox is not an address: $mailbox")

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
  ): Seq[Record] =
    val spfAlias = Some(legacyApexTxtPulumiName(domain))
    val dmarcContent = dmarcTxt(dmarc.getOrElse(defaultDmarcPolicy(dkim.isDefined)))
    val mail: Seq[Record] = dkim.fold(
      Seq(
        Record.Txt(apexDnsName, spfRefuse, alias = spfAlias),
        Record.Mx(mxDnsName, nullMxTarget, nullMxPriority),
        Record.Txt(dmarcDnsName, dmarcContent)
      )
    )(content => Seq(
      Record.Txt(apexDnsName, spfGoogle, alias = spfAlias),
      Record.Txt(dkimDnsName, TxtValue.alreadyQuoted(content)),
      Record.Mx(mxDnsName, mxTarget, 1),
      Record.Txt(dmarcDnsName, dmarcContent)
    ))
    if verifications.isEmpty then mail
    else mail ++ verifications.map(verificationRecord(domain, _))

  private def verificationRecord(domain: String, value: String): Record =
    val id = verificationId(value)
    Record.Txt(
      apexDnsName,
      quoteTxt(value),
      suffix = Some(id),
      alias = Some(legacyApexTxtPulumiName(domain, id))
    )

  // Logical name of an apex TXT from when its DNS name was the zone domain.
  // SPF is dnsRecord:<zone>-TXT-<zone>. A verification adds -<id>.
  // The resource name is now dnsRecord:<zone>-TXT-@[-<id>]. Keep this until every stack
  // has applied the alias. Deleting it in the same change replaces the records.
  def legacyApexTxtPulumiName(domain: String): String =
    Names.dnsRecordPulumiName(domain, "TXT", domain)

  def legacyApexTxtPulumiName(domain: String, suffix: String): String =
    Names.dnsRecordPulumiName(domain, "TXT", domain, suffix)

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
    def check(host: String): Unit =
      rejectMixedCaseLabel(domain, host)
      if taken.contains(host) then
        throw IllegalArgumentException(
          s"proxied CNAME label $host is already used in zone $domain"
        )
    def claim(host: String): Unit =
      check(host)
      taken = taken + host
