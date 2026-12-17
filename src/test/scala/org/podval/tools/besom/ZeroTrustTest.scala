package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class ZeroTrustTest extends AnyFunSuite:
  private val tunnelUuid = "11111111-2222-4333-8444-555555555555"
  private val accountId = "0123456789abcdef0123456789abcdef"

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
    assert(Names.remoteTunnelIngress("app.example.test", "http://127.0.0.1:5000") == Seq(
      Names.TunnelIngressRule(
        Some("app.example.test"),
        "http://127.0.0.1:5000",
        Some("app.example.test")
      ),
      Names.TunnelIngressRule(None, "http_status:404", None)
    ))
    assert(Names.tunnelCatchAllService == "http_status:404")
    assert(Names.dnsLabel("app.example.test", "example.test") == "app")
    assert(Names.dnsLabel("example.test", "example.test") == "@")
    val outside = intercept[IllegalArgumentException](Names.dnsLabel("app.other.test", "example.test"))
    assert(outside.getMessage == "app.other.test is not in zone example.test")
    assert(Names.dnsRecordPulumiName("example.test", "CNAME", "app") == "dnsRecord:example.test-CNAME-app")

  test("tunnel and access logical names"):
    assert(Names.tunnelPulumiName("gramps") == "tunnel:gramps")
    assert(Names.tunnelConfigPulumiName("gramps") == "tunnelConfig:gramps")
    assert(Names.tunnelSecretPulumiName("gramps") == "tunnelSecret:gramps")
    assert(Names.tunnelSecretBytes == 32)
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
    assert(Names.cloudflareAccessCallback("team.example.test") ==
      "https://team.example.test/cdn-cgi/access/callback")
    assert(Names.requireAllowedEmails(Seq("ada@example.test")) == Seq("ada@example.test"))
    assert(Names.requireAllowedEmails(Seq("ada@example.test", "ada.lovelace@example.test")) ==
      Seq("ada@example.test", "ada.lovelace@example.test"))
    val empty = intercept[IllegalArgumentException](Names.requireAllowedEmails(Seq.empty))
    assert(empty.getMessage == "allowed email list is empty")
    val bad = intercept[IllegalArgumentException](Names.requireAllowedEmails(Seq("ada")))
    assert(bad.getMessage == "allowed email is not an address: ada")

  test("tunnel token matches cloudflared TunnelToken.Encode"):
    // 32 bytes of 0x01. Go json.Marshal of TunnelSecret []byte, field order a, s, t,
    // then base64.StdEncoding. Checked against `go run` of that struct.
    val secret = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE="
    val expected =
      "eyJhIjoiMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWYiLCJzIjoiQVFFQkFRRUJBUUVCQVFFQkFRRUJBUUVCQVFFQkFRRUJBUUVCQVFFQkFRRT0iLCJ0IjoiMTExMTExMTEtMjIyMi00MzMzLTg0NDQtNTU1NTU1NTU1NTU1In0="
    assert(Names.tunnelToken(accountId, tunnelUuid, secret) == expected)
    assert(Names.tunnelToken(accountId, s"$accountId/$tunnelUuid", secret) == expected)
    val decoded = new String(
      java.util.Base64.getDecoder.decode(expected),
      java.nio.charset.StandardCharsets.UTF_8
    )
    assert(decoded ==
      s"""{"a":"$accountId","s":"$secret","t":"$tunnelUuid"}""")
    val empty = intercept[IllegalArgumentException](Names.tunnelToken("", tunnelUuid, secret))
    assert(empty.getMessage == "tunnel token account id was empty")
    val bad = intercept[IllegalArgumentException](Names.tunnelToken(accountId, tunnelUuid, "not-base64"))
    assert(bad.getMessage == "tunnel secret was not standard base64")
    assert(!bad.getMessage.contains("not-base64"))
    val short = intercept[IllegalArgumentException](Names.tunnelToken(accountId, tunnelUuid, "YQ=="))
    assert(short.getMessage == "tunnel secret was shorter than 32 bytes")

  test("google oauth client keys"):
    assert(Names.googleOAuthNamespace == "googleOAuth")
    assert(Names.googleOAuthClientIdKey("cloudflareAccess") == "cloudflareAccessClientId")
    assert(Names.googleOAuthClientSecretKey("cloudflareAccess") == "cloudflareAccessClientSecret")
    assert(Names.googleOAuthClientIdKey("gramps") == "grampsClientId")
    assert(Names.googleOAuthClientSecretKey("gramps") == "grampsClientSecret")
    assert(Names.googleOAuthFullKey(Names.googleOAuthClientIdKey("gramps")) == "googleOAuth:grampsClientId")
    assert(Names.googleOAuthFullKey(Names.googleOAuthClientSecretKey("cloudflareAccess")) ==
      "googleOAuth:cloudflareAccessClientSecret")
    assert(Names.googleOAuthMissingSecret("googleOAuth:grampsClientId") ==
      "Missing required secret configuration 'googleOAuth:grampsClientId'. " +
        "Set it with `pulumi config set --secret googleOAuth:grampsClientId`.")
    assert(Names.googleOAuthMissingSecret(Names.googleOAuthFullKey(Names.googleOAuthClientSecretKey("gramps"))) ==
      "Missing required secret configuration 'googleOAuth:grampsClientSecret'. " +
        "Set it with `pulumi config set --secret googleOAuth:grampsClientSecret`.")
    val empty = intercept[IllegalArgumentException](Names.googleOAuthClientIdKey(""))
    assert(empty.getMessage == "Google OAuth client name is empty")
    val blank = intercept[IllegalArgumentException](Names.googleOAuthClientSecretKey("   "))
    assert(blank.getMessage == "Google OAuth client name is empty")

  test("missing google oauth config maps to the namespaced key; other messages do not"):
    val fullKey = "googleOAuth:grampsClientId"
    val mapped = Names.googleOAuthMappedFailure(
      fullKey,
      "Missing required configuration variable 'grampsClientId'"
    )
    assert(mapped == Some(Names.googleOAuthMissingSecret(fullKey)))
    assert(Names.googleOAuthMappedFailure(fullKey, null) == None)
    assert(Names.googleOAuthMappedFailure(fullKey, "") == None)
    assert(Names.googleOAuthMappedFailure(fullKey, "configuration value is not a string") == None)

  test("tunnel token escapes quotes, slashes, and controls in the account id"):
    val secret = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE="
    val account = "a\"b\\c\n\r\t\u0001"
    val token = Names.tunnelToken(account, tunnelUuid, secret)
    val decoded = new String(
      java.util.Base64.getDecoder.decode(token),
      java.nio.charset.StandardCharsets.UTF_8
    )
    val escapedControl = "\\" + "u0001"
    assert(decoded ==
      "{\"a\":\"a\\\"b\\\\c\\n\\r\\t" + escapedControl + "\",\"s\":\"" + secret + "\",\"t\":\"" + tunnelUuid + "\"}")
    assert(!decoded.contains("\u0001"))
