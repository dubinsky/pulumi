package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class ZeroTrustTest extends AnyFunSuite:
  private val tunnelUuid = "f70ff985-a4ef-4643-bbbc-4a0ed4fc8415"
  private val accountId = "b0a1107151bff605a741c02792bd405d"

  test("tunnel cname uses the uuid, including when the provider id has a prefix"):
    assert(Names.cloudflareUuid(tunnelUuid) == tunnelUuid)
    assert(Names.cloudflareUuid(s"$accountId/$tunnelUuid") == tunnelUuid)
    assert(Names.cloudflareUuid(s"accounts/$accountId/$tunnelUuid") == tunnelUuid)
    assert(Names.tunnelCnameTarget(tunnelUuid) == s"$tunnelUuid.cfargotunnel.com")
    assert(Names.tunnelCnameTarget(s"$accountId/$tunnelUuid") == s"$tunnelUuid.cfargotunnel.com")
    assert(Names.tunnelCnameSuffix == "cfargotunnel.com")
    assert(Names.remoteTunnelConfigSrc == "cloudflare")
    val empty = intercept[IllegalArgumentException](Names.cloudflareUuid("accounts/"))
    assert(empty.getMessage == "Cloudflare resource id had no uuid: accounts/")

  test("ingress keeps the public Host and ends in a 404 catch-all"):
    assert(Names.remoteTunnelIngress("gramps.podval.org", "http://127.0.0.1:5000") == Seq(
      Names.TunnelIngressRule(
        Some("gramps.podval.org"),
        "http://127.0.0.1:5000",
        Some("gramps.podval.org")
      ),
      Names.TunnelIngressRule(None, "http_status:404", None)
    ))
    assert(Names.tunnelCatchAllService == "http_status:404")
    assert(Names.dnsLabel("gramps.podval.org", "podval.org") == "gramps")
    assert(Names.dnsLabel("podval.org", "podval.org") == "@")
    val outside = intercept[IllegalArgumentException](Names.dnsLabel("gramps.example.org", "podval.org"))
    assert(outside.getMessage == "gramps.example.org is not in zone podval.org")
    assert(Names.dnsRecordPulumiName("podval.org", "CNAME", "gramps") == "dnsRecord:podval.org-CNAME-gramps")

  test("tunnel and access logical names"):
    assert(Names.tunnelPulumiName("gramps") == "tunnel:gramps")
    assert(Names.tunnelConfigPulumiName("gramps") == "tunnelConfig:gramps")
    assert(Names.accessApplicationPulumiName("gramps") == "accessApplication:gramps")
    assert(Names.accessIdentityProviderPulumiName("Google") == "accessIdentityProvider:Google")

  test("access application is self-hosted, 24h, google-only, allow by email"):
    assert(Names.accessSessionDuration == "24h")
    assert(Names.selfHostedAccessType == "self_hosted")
    assert(Names.accessAllowDecision == "allow")
    assert(Names.accessAllowPolicyName == "allow-emails")
    assert(Names.accessPolicyPrecedence == 1)
    assert(Names.accessAutoRedirectToIdentity == true)
    assert(Names.accessPublicDestinationType == "public")
    assert(Names.googleIdentityProviderType == "google")
    assert(Names.cloudflareAccessCallback("podvalorg.cloudflareaccess.com") ==
      "https://podvalorg.cloudflareaccess.com/cdn-cgi/access/callback")
    assert(Names.requireAllowedEmails(Seq("dub@podval.org")) == Seq("dub@podval.org"))
    assert(Names.requireAllowedEmails(Seq("dub@podval.org", "nina@podval.org")) ==
      Seq("dub@podval.org", "nina@podval.org"))
    val empty = intercept[IllegalArgumentException](Names.requireAllowedEmails(Seq.empty))
    assert(empty.getMessage == "allowed email list is empty")
    val bad = intercept[IllegalArgumentException](Names.requireAllowedEmails(Seq("dub")))
    assert(bad.getMessage == "allowed email is not an address: dub")

  test("tunnel token text is one line and does not echo the token on failure"):
    assert(Names.tunnelTokenText("  eyJhbGciOiJIUzI1NiJ9  ") == "eyJhbGciOiJIUzI1NiJ9\n")
    val empty = intercept[IllegalArgumentException](Names.tunnelTokenText("  "))
    assert(empty.getMessage == "Cloudflare tunnel token was empty")
    val broken = intercept[IllegalArgumentException](Names.tunnelTokenText("ab\ncd"))
    assert(broken.getMessage == "Cloudflare tunnel token was not a single line")
    assert(!broken.getMessage.contains("ab"))

  test("google oauth config keys and the origin client json"):
    assert(Names.googleOAuthNamespace == "googleOAuth")
    assert(Names.googleOAuthAccessClientIdKey == "accessClientId")
    assert(Names.googleOAuthAccessClientSecretKey == "accessClientSecret")
    assert(Names.googleOAuthAppClientIdKey == "appClientId")
    assert(Names.googleOAuthAppClientSecretKey == "appClientSecret")
    assert(Names.googleOAuthJson("client-id", "client-secret") ==
      "{\"client_id\":\"client-id\",\"client_secret\":\"client-secret\"}\n")
    assert(Names.googleOAuthJson("a\"b", "c\\d") ==
      "{\"client_id\":\"a\\\"b\",\"client_secret\":\"c\\\\d\"}\n")
    val empty = intercept[IllegalArgumentException](Names.googleOAuthJson("", "s3cr3t-value"))
    assert(empty.getMessage == "google oauth client id and secret must be non-empty")
    assert(!empty.getMessage.contains("s3cr3t-value"))
