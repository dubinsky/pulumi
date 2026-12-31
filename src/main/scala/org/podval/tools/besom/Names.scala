package org.podval.tools.besom

// Pulumi logical names and DNS strings. Callers invoke these from the current
// Output position. A new flatMap is not required, and Besom types stay out so tests can lock the text.
// Inline resource names stay here. Besom rejects a non-inline name at the resource argument.
private[besom] object Names:
  export ZoneRecords.*
  export RedirectRules.*
  export GcpNames.*
  export TunnelToken.*
  export AccessNames.*

  // DnsZone constructor calls this before Zone(). Tests lock the same sequence without Besom.
  // Defined here, not only exported from RedirectRules: an unchanged Names.scala can keep a stale export.
  // The proxy check runs only here. requirePathRedirect stays the path, URL, and host syntax check.
  def requirePathRedirects(
    domain: String,
    redirects: Seq[(String, String, Option[Seq[String]])],
    web: Web,
    cnames: Seq[(String, String)]
  ): Unit =
    val proxied = proxiedPathRedirectHosts(domain, web, cnames)
    val resolved = redirects.map { case (path, to, hosts) =>
      val resolvedHosts = requirePathRedirect(domain, path, to, hosts)
      resolvedHosts.foreach { host =>
        if !proxied.contains(host) then
          throw IllegalArgumentException(
            s"path redirect $path in zone $domain matches a host that is not proxied: $host"
          )
      }
      (path, resolvedHosts)
    }
    resolved.zipWithIndex.foreach { case ((path, hosts), index) =>
      val earlier = resolved.take(index)
      if earlier.exists { case (earlierPath, earlierHosts) =>
          earlierPath == path && earlierHosts.exists(hosts.contains)
        }
      then
        throw IllegalArgumentException(s"duplicate path redirect $path in zone $domain")
    }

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

  // One choice for DnsZone.record. The arm selects the inline name. The options kind
  // selects ResourceOptions. replaceCname wins over pulumiSuffix and ignores pulumiAlias.
  def dnsRecordChoice(
    domain: String,
    name: String,
    replaceCname: Boolean,
    pulumiSuffix: Option[String],
    pulumiAlias: Option[String]
  ): DnsRecordChoice =
    val arm =
      if replaceCname then DnsRecordNameArm.ReplaceCname
      else pulumiSuffix match
        case Some(suffix) => DnsRecordNameArm.Suffixed(suffix)
        case None => DnsRecordNameArm.Plain
    val options = arm match
      case DnsRecordNameArm.ReplaceCname =>
        DnsRecordOptionsKind.ReplaceCnameOptions(replaceCnameAlias(domain, name))
      case DnsRecordNameArm.Suffixed(_) | DnsRecordNameArm.Plain =>
        pulumiAlias match
          case Some(aliasName) => DnsRecordOptionsKind.AliasOptions(aliasName)
          case None => DnsRecordOptionsKind.PlainOptions
    DnsRecordChoice(arm, options)

  inline def rulesetPulumiName(domain: String): String = s"ruleset:$domain"
  inline def configRulesetPulumiName(domain: String): String = s"configRuleset:$domain"

  inline def serviceAccountPulumiName(id: String, projectId: String): String =
    s"serviceAccount:$id@$projectId"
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
  inline def groupPulumiName(groupEmail: String): String = s"group:$groupEmail"
  inline def groupMembershipName(groupEmail: String, userResourceName: String): String =
    s"group:$groupEmail/$userResourceName"

  inline def tunnelPulumiName(name: String): String = s"tunnel:$name"
  inline def tunnelConfigPulumiName(name: String): String = s"tunnelConfig:$name"
  inline def tunnelSecretPulumiName(name: String): String = s"tunnelSecret:$name"

  inline def accessApplicationPulumiName(name: String): String = s"accessApplication:$name"
  inline def accessIdentityProviderPulumiName(name: String): String = s"accessIdentityProvider:$name"
  inline val googleOAuthNamespace = "googleOAuth"
