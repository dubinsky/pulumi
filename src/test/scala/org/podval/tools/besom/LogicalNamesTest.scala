package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class LogicalNamesTest extends AnyFunSuite:
  test("SPF, MX, CAA, DKIM, and DMARC names"):
    assert(Names.mxDnsName == "@")
    assert(Names.caaDnsName == "@")
    assert(Names.dkimDnsName == "google._domainkey")
    assert(Names.dmarcDnsName == "_dmarc")
    assert(Names.dnsRecordPulumiName("example.test", "TXT", "example.test") == "dnsRecord:example.test-TXT-example.test")
    assert(Names.dnsRecordPulumiName("example.test", "TXT", "google._domainkey") == "dnsRecord:example.test-TXT-google._domainkey")
    assert(Names.dnsRecordPulumiName("example.test", "MX", "@") == "dnsRecord:example.test-MX-@")
    assert(Names.dnsRecordPulumiName("example.test", "TXT", "_dmarc") == "dnsRecord:example.test-TXT-_dmarc")
    assert(Names.caaPulumiName("example.test", "issue", "pki.goog") == "dnsRecord:example.test-CAA-issue-pki.goog")
    assert(Names.caaPulumiName("example.test", "issue", "letsencrypt.org") == "dnsRecord:example.test-CAA-issue-letsencrypt.org")
    assert(Names.caaPulumiName("example.test", "issuewild", "pki.goog") == "dnsRecord:example.test-CAA-issuewild-pki.goog")
    assert(Names.caaPulumiName("example.test", "issuewild", "letsencrypt.org") == "dnsRecord:example.test-CAA-issuewild-letsencrypt.org")

  test("zone, zone setting, and DNSSEC logical names"):
    assert(Names.zonePulumiName("example.test") == "zone:example.test")
    assert(Names.zonePulumiName("archive.test") == "zone:archive.test")
    assert(Names.zoneSettingPulumiName("example.test", "always_use_https") == "zoneSetting:example.test:always_use_https")
    assert(Names.zoneSettingPulumiName("example.test", "min_tls_version") == "zoneSetting:example.test:min_tls_version")
    assert(Names.zoneSettingPulumiName("example.test", "ssl") == "zoneSetting:example.test:ssl")
    assert(Names.zoneDnssecPulumiName("sample.test") == "zoneDnssec:sample.test")

  test("ruleset logical name and args"):
    assert(Names.rulesetPulumiName("alias.test") == "ruleset:alias.test")
    assert(Names.rulesetPulumiName("sample.test") == "ruleset:sample.test")
    assert(Names.configRulesetPulumiName("alias.test") == "configRuleset:alias.test")
    assert(Names.configRulesetPulumiName("sample.test") == "configRuleset:sample.test")
    assert(Names.rulesetEntrypointName == "default")
    assert(Names.rulesetPhase == "http_request_dynamic_redirect")
    assert(Names.configRulesetPhase == "http_config_settings")
    assert(Names.rulesetKind == "zone")
    assert(Names.configRuleAction == "set_config")
    assert(Names.bucketSslMode == "flexible")

  test("ignoreChanges tokens"):
    assert(Names.ignoreInitialGroupConfig == "initialGroupConfig")
    assert(Names.ignoreCreateIgnoreAlreadyExists == "createIgnoreAlreadyExists")
    assert(Names.ignoreRulesetName == "name")

  test("host redirect expression, target, status, and query flag"):
    assert(Names.hostMatchExpression(Seq("alias.test", "www.alias.test")) ==
      """(http.host eq "alias.test") or (http.host eq "www.alias.test")""")
    assert(Names.hostMatchExpression(Seq("sample.test")) == """(http.host eq "sample.test")""")
    assert(Names.hostRedirectTargetExpression("www.example.test") ==
      """concat("https://www.example.test", http.request.uri.path)""")
    val quotedTarget = intercept[IllegalArgumentException] {
      Names.hostRedirectTargetExpression("www.example.test\"")
    }
    assert(quotedTarget.getMessage == "hostname is not valid: www.example.test\"")
    val slashTarget = intercept[IllegalArgumentException] {
      Names.hostRedirectTargetExpression("www.example.test\\")
    }
    assert(slashTarget.getMessage == "hostname is not valid: www.example.test\\")
    val quotedHost = intercept[IllegalArgumentException] {
      Names.hostMatchExpression(Seq("alias.test\""))
    }
    assert(quotedHost.getMessage == "hostname is not valid: alias.test\"")
    assert(Names.redirectStatusCode == 301)
    assert(Names.redirectPreserveQueryString == true)

  test("path redirect expression uses targetUrl value"):
    assert(Names.pathMatchExpression(Seq("books.test", "www.books.test"), "/book.pdf") ==
      """((http.host eq "books.test") or (http.host eq "www.books.test")) and (http.request.uri.path eq "/book.pdf")""")
    assert(Names.pathRedirectHosts("books.test", "/book.pdf", None) == Seq("books.test", "www.books.test"))
    assert(Names.pathRedirectHosts("books.test", "/book.pdf", Some(Seq("books.test"))) == Seq("books.test"))
    val emptyHosts = intercept[IllegalArgumentException] {
      Names.pathRedirectHosts("books.test", "/book.pdf", Some(Seq.empty))
    }
    assert(emptyHosts.getMessage == "path redirect /book.pdf in zone books.test has no hosts")
    assert(Names.pathRuleDescription("/book.pdf", "https://www.books.test/book/book.pdf") ==
      "/book.pdf -> https://www.books.test/book/book.pdf")
    assert(Names.redirectStatusCode == 301)
    assert(Names.redirectPreserveQueryString == true)

  test("UriPath rejects quote, missing slash, whitespace, backslash, query, and fragment"):
    val backslash = intercept[IllegalArgumentException] {
      Names.pathMatchExpression(Seq("books.test"), "/book.pdf\\")
    }
    assert(backslash.getMessage == "URI path is not valid: /book.pdf\\")
    val quoted = intercept[IllegalArgumentException] {
      Names.pathMatchExpression(Seq("books.test"), "/book\".pdf")
    }
    assert(quoted.getMessage == "URI path is not valid: /book\".pdf")
    val missingSlash = intercept[IllegalArgumentException] {
      Names.pathMatchExpression(Seq("books.test"), "book.pdf")
    }
    assert(missingSlash.getMessage == "URI path is not valid: book.pdf")
    val spaced = intercept[IllegalArgumentException] {
      Names.pathMatchExpression(Seq("books.test"), "/book pdf")
    }
    assert(spaced.getMessage == "URI path is not valid: /book pdf")
    val query = intercept[IllegalArgumentException] {
      Names.pathMatchExpression(Seq("books.test"), "/book.pdf?x")
    }
    assert(query.getMessage == "URI path is not valid: /book.pdf?x")
    val fragment = intercept[IllegalArgumentException] {
      Names.pathMatchExpression(Seq("books.test"), "/book.pdf#x")
    }
    assert(fragment.getMessage == "URI path is not valid: /book.pdf#x")

  test("path redirect target must be an absolute http or https URL with a host"):
    val openTorah = "https://www.chumashquestions.org/book/book.pdf"
    assert(Names.requireAbsoluteUrl(openTorah) == openTorah)
    assert(Names.requireAbsoluteUrl("http://www.chumashquestions.org/book/book.pdf") ==
      "http://www.chumashquestions.org/book/book.pdf")
    assert(Names.requireAbsoluteUrl("HTTPS://www.chumashquestions.org/book/book.pdf") ==
      "HTTPS://www.chumashquestions.org/book/book.pdf")
    assert(Names.requireAbsoluteUrl("HTTP://www.chumashquestions.org/book/book.pdf") ==
      "HTTP://www.chumashquestions.org/book/book.pdf")
    assert(Names.requireAbsoluteUrl("https://www.chumashquestions.org/book/book.pdf#page=1") ==
      "https://www.chumashquestions.org/book/book.pdf#page=1")
    assert(Names.requireAbsoluteUrl("https://www.chumashquestions.org:443/book/book.pdf") ==
      "https://www.chumashquestions.org:443/book/book.pdf")
    assert(Names.requireAbsoluteUrl("https://[2001:db8::1]/book/book.pdf") ==
      "https://[2001:db8::1]/book/book.pdf")
    assert(Names.requireAbsoluteUrl("https://[2001:db8::1]:65535/book/book.pdf") ==
      "https://[2001:db8::1]:65535/book/book.pdf")
    assert(Names.requireAbsoluteUrl("https://xn--bcher-kva.example/book.pdf") ==
      "https://xn--bcher-kva.example/book.pdf")
    assert(Names.requireAbsoluteUrl("https://bücher.example/book.pdf") ==
      "https://xn--bcher-kva.example/book.pdf")
    val underscore = intercept[IllegalArgumentException] {
      Names.requireAbsoluteUrl("https://foo_bar.example/book.pdf")
    }
    assert(underscore.getMessage ==
      "path redirect target is not an absolute URL: https://foo_bar.example/book.pdf")
    Seq(
      "www.chumashquestions.org/book/book.pdf",
      "/book/book.pdf",
      "https://",
      "https:///book",
      "https://?x",
      "https://#x",
      "HTTPS://?x",
      "https://:80",
      "https://[::1",
      "https://www.chumashquestions.org:abc/book/book.pdf",
      "https://user@www.chumashquestions.org/book/book.pdf"
    ).foreach { to =>
      val failure = intercept[IllegalArgumentException](Names.requireAbsoluteUrl(to))
      assert(failure.getMessage == s"path redirect target is not an absolute URL: $to")
    }
    val spaced = intercept[IllegalArgumentException] {
      Names.requireAbsoluteUrl("https://www.chumashquestions.org/book pdf")
    }
    assert(spaced.getMessage ==
      "path redirect target is not an absolute URL: https://www.chumashquestions.org/book pdf")
    val query = "https://www.chumashquestions.org/book/book.pdf?download=1"
    val queryFailure = intercept[IllegalArgumentException](Names.requireAbsoluteUrl(query))
    assert(queryFailure.getMessage ==
      s"path redirect target must not include a query; preserveQueryString drops it: $query")
    Seq(
      "https://example.com:",
      "https://example.com:/x",
      "https://[2001:db8::1]:/x"
    ).foreach { to =>
      val failure = intercept[IllegalArgumentException](Names.requireAbsoluteUrl(to))
      assert(failure.getMessage == s"path redirect target has an empty port: $to")
    }
    Seq(
      "https://example.com:0/x",
      "https://example.com:65536/x"
    ).foreach { to =>
      val failure = intercept[IllegalArgumentException](Names.requireAbsoluteUrl(to))
      assert(failure.getMessage == s"path redirect target port is out of range: $to")
    }

  test("requirePathRedirect rejects a bad path and a bad custom host"):
    val badPath = intercept[IllegalArgumentException] {
      Names.requirePathRedirect("books.test", "book.pdf", "https://www.books.test/book.pdf", None)
    }
    assert(badPath.getMessage == "URI path is not valid: book.pdf")
    val badHost = intercept[IllegalArgumentException] {
      Names.requirePathRedirect(
        "books.test",
        "/book.pdf",
        "https://www.books.test/book.pdf",
        Some(Seq("books.test\""))
      )
    }
    assert(badHost.getMessage == "hostname is not valid: books.test\"")

  test("requirePathRedirects is the constructor check for each path redirect"):
    val pages = Web.GitHubPages("example.github.io")
    Names.requirePathRedirects(
      "books.test",
      Seq(("/book.pdf", "https://www.books.test/book.pdf", None)),
      pages,
      Seq.empty
    )
    val badPath = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(
          ("/book.pdf", "https://www.books.test/book.pdf", None),
          ("book.pdf", "https://www.books.test/book.pdf", None)
        ),
        pages,
        Seq.empty
      )
    }
    assert(badPath.getMessage == "URI path is not valid: book.pdf")
    val missingHost = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(("/book.pdf", "https://?x", None)),
        pages,
        Seq.empty
      )
    }
    assert(missingHost.getMessage == "path redirect target is not an absolute URL: https://?x")
    val query = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(("/book.pdf", "https://www.books.test/book.pdf?download=1", None)),
        pages,
        Seq.empty
      )
    }
    assert(query.getMessage ==
      "path redirect target must not include a query; preserveQueryString drops it: https://www.books.test/book.pdf?download=1")

  test("path redirect hosts are lowercased for the match expression"):
    assert(Names.requirePathRedirect(
      "books.test",
      "/book.pdf",
      "https://www.books.test/book.pdf",
      Some(Seq("WWW.books.test"))
    ) == Seq("www.books.test"))
    assert(Names.requirePathRedirect("Books.test", "/book.pdf", "https://www.books.test/book.pdf", None) ==
      Seq("books.test", "www.books.test"))
    assert(Names.pathMatchExpression(Seq("WWW.books.test"), "/book.pdf") ==
      """((http.host eq "www.books.test")) and (http.request.uri.path eq "/book.pdf")""")
    assert(Names.requirePathRedirect(
      "books.test",
      "/book.pdf",
      "https://www.books.test/book.pdf",
      Some(Seq("books.test", "www.books.test"))
    ) == Seq("books.test", "www.books.test"))
    assert(Names.requirePathRedirect(
      "Books.test",
      "/book.pdf",
      "https://www.books.test/book.pdf",
      Some(Seq("books.test"))
    ) == Seq("books.test"))

  test("path redirects reject intersecting hosts for the same path"):
    val pages = Web.GitHubPages("example.github.io")
    Names.requirePathRedirects(
      "books.test",
      Seq(
        ("/book.pdf", "https://www.books.test/book.pdf", Some(Seq("books.test"))),
        ("/book.pdf", "https://www.books.test/other.pdf", Some(Seq("www.books.test")))
      ),
      pages,
      Seq.empty
    )
    val duplicate = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(
          ("/book.pdf", "https://www.books.test/book.pdf", None),
          ("/book.pdf", "https://www.books.test/other.pdf", Some(Seq("BOOKS.test")))
        ),
        pages,
        Seq.empty
      )
    }
    assert(duplicate.getMessage == "duplicate path redirect /book.pdf in zone books.test")

  test("path redirects reject a host this zone does not proxy"):
    val pages = Web.GitHubPages("example.github.io")
    Names.requirePathRedirects(
      "books.test",
      Seq(("/book.pdf", "https://www.books.test/book.pdf", Some(Seq("WWW.books.test")))),
      pages,
      Seq.empty
    )
    Names.requirePathRedirects(
      "alias.test",
      Seq(("/old", "https://www.example.test/old", None)),
      Web.Alias("www.example.test"),
      Seq.empty
    )
    Names.requirePathRedirects(
      "sites.test",
      Seq(("/page", "https://www.sites.test/page", Some(Seq("sites.test")))),
      Web.GoogleSites,
      Seq.empty
    )
    Names.requirePathRedirects(
      "books.test",
      Seq(("/book.pdf", "https://www.books.test/book.pdf", Some(Seq("Games.books.test")))),
      pages,
      Seq("games" -> Names.bucketCname)
    )
    val googleDefault = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "sites.test",
        Seq(("/page", "https://www.sites.test/page", None)),
        Web.GoogleSites,
        Seq.empty
      )
    }
    assert(googleDefault.getMessage ==
      "path redirect /page in zone sites.test matches a host that is not proxied: www.sites.test")
    val dnsOnlyPages = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(("/book.pdf", "https://www.books.test/book.pdf", None)),
        Web.GitHubPages("example.github.io", proxied = false),
        Seq.empty
      )
    }
    assert(dnsOnlyPages.getMessage ==
      "path redirect /book.pdf in zone books.test matches a host that is not proxied: books.test")
    val extraCname = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(("/book.pdf", "https://www.books.test/book.pdf", Some(Seq("HA.books.test")))),
        pages,
        Seq("ha" -> "app.books.test")
      )
    }
    assert(extraCname.getMessage ==
      "path redirect /book.pdf in zone books.test matches a host that is not proxied: ha.books.test")
    val laterCname = intercept[IllegalArgumentException] {
      Names.requirePathRedirects(
        "books.test",
        Seq(("/book.pdf", "https://www.books.test/book.pdf", Some(Seq("app.books.test")))),
        pages,
        Seq.empty
      )
    }
    assert(laterCname.getMessage ==
      "path redirect /book.pdf in zone books.test matches a host that is not proxied: app.books.test")

  test("host redirect hosts and targets are lowercased for the match expression"):
    val alias = Names.hostRedirectFor("Alias.test", "WWW.example.test", ApexMode.Alias)
    assert(alias == Some(Names.HostRedirect(Seq("alias.test", "www.alias.test"), "www.example.test")))
    assert(Names.hostMatchExpression(alias.get.hosts) ==
      """(http.host eq "alias.test") or (http.host eq "www.alias.test")""")
    assert(Names.hostRedirectTargetExpression("WWW.example.test") ==
      """concat("https://www.example.test", http.request.uri.path)""")
    val google = Names.hostRedirectFor("Sample.test", "ghs.googlehosted.com", ApexMode.GoogleOrigin)
    assert(google == Some(Names.HostRedirect(Seq("sample.test"), "www.sample.test")))

  test("bucket SSL hosts are lowercased from a mixed-case domain"):
    assert(Names.bucketCnameHost("Books.test", "facsimiles") == "facsimiles.books.test")
    assert(Names.hostMatchExpression(Seq(Names.bucketCnameHost("Books.test", "facsimiles"))) ==
      """(http.host eq "facsimiles.books.test")""")
    assert(Names.zonePulumiName("Books.test") == "zone:Books.test")

  test("alias alias.test rule description and ruleset description"):
    val domain = "alias.test"
    val to = "www.example.test"
    val hosts = Seq("alias.test", "www.alias.test")
    val mode = Web.apexMode(Web.Alias(to))
    assert(mode == ApexMode.Alias)
    assert(Names.hostRedirectFor(domain, to, mode) ==
      Some(Names.HostRedirect(hosts, to)))
    val ruleDescription = Names.hostRuleDescription(hosts, to)
    val rulesetDescription = Names.hostRulesetDescription(domain, to)
    assert(ruleDescription == "alias.test, www.alias.test -> www.example.test")
    assert(rulesetDescription == "alias.test -> www.example.test")
    assert(Names.rulesetDescription(Some(rulesetDescription), None) == "alias.test -> www.example.test")
    assert(Names.httpsSetting(alwaysUseHttps = false, mode) == "on")
    assert(Names.apexAndWwwRecords(domain, to, proxied = false, mode) == Seq(
      Record.A("@", "192.0.2.1", orangeCloud = true, replace = true),
      Record.A("www", "192.0.2.1", orangeCloud = true, replace = true)
    ))
    // record's replaceCname branch calls replaceCnamePulumiName. Besom rejects a shared call
    // as a resource name, so this test names that def and does not keep a second if.
    assert(Names.replaceCnamePulumiName(domain, "@") == "dnsRecord:alias.test-A-@")
    assert(Names.replaceCnameAlias(domain, "@") == "dnsRecord:alias.test-CNAME-@")
    assert(Names.replaceCnamePulumiName(domain, "www") == "dnsRecord:alias.test-A-www")
    assert(Names.replaceCnameAlias(domain, "www") == "dnsRecord:alias.test-CNAME-www")

  test("organization IAM terraform@example-infra billing.admin"):
    assert(Names.serviceAccountPulumiName("terraform", "example-infra") == "serviceAccount:terraform@example-infra")
    assert(Names.organizationIamName("serviceAccount:terraform@example-infra", "billing.admin") ==
      "serviceAccount:terraform@example-infra/role:billing.admin")
    assert(Names.serviceAccountMemberName("terraform", "example-infra") ==
      "serviceAccount:terraform@example-infra.iam.gserviceaccount.com")
    assert(Names.serviceAccountResourceName("terraform", "example-infra") ==
      "projects/example-infra/serviceAccounts/terraform@example-infra.iam.gserviceaccount.com")
    assert(Names.iamRole("billing.admin") == "roles/billing.admin")

  test("ProjectIam.users rejects the first repeated user"):
    val ada = User("ada", "example.test")
    val grace = User("grace", "example.test")
    IamBindings.requireDistinctUsers("sample-firebase", Seq(ada, grace))
    val duplicate = intercept[IllegalArgumentException] {
      IamBindings.requireDistinctUsers("sample-firebase", Seq(ada, grace, ada))
    }
    assert(duplicate.getMessage == "duplicate project IAM user ada@example.test in project sample-firebase")

  test("ProjectIam ada.lovelace keeps the dot"):
    assert(Names.mailbox("ada.lovelace", "sample.test") == "ada.lovelace@sample.test")
    assert(Names.userResourceName("ada.lovelace", "sample.test") == "user:ada.lovelace@sample.test")
    assert(Names.projectIamName(
      "sample-firebase",
      "user:ada.lovelace@sample.test",
      "identitytoolkit.viewer"
    ) == "project:sample-firebase/user:ada.lovelace@sample.test/role:identitytoolkit.viewer")
    assert(Names.iamRole("identitytoolkit.viewer") == "roles/identitytoolkit.viewer")

  test("BucketIam treasure-hunt on sample-games"):
    assert(Names.serviceAccountPulumiName("treasure-hunt", "sample-games") ==
      "serviceAccount:treasure-hunt@sample-games")
    assert(Names.bucketIamName(
      "treasure-hunt.sample.test",
      "serviceAccount:treasure-hunt@sample-games",
      "storage.objectAdmin"
    ) == "treasure-hunt.sample.test/serviceAccount:treasure-hunt@sample-games/role:storage.objectAdmin")
    assert(Names.serviceAccountMemberName("treasure-hunt", "sample-games") ==
      "serviceAccount:treasure-hunt@sample-games.iam.gserviceaccount.com")
    assert(Names.iamRole("storage.objectAdmin") == "roles/storage.objectAdmin")

  test("google origin sample.test www is a DNS-only CNAME"):
    assert(Names.googleHostedCname == "ghs.googlehosted.com")
    val mode = Web.apexMode(Web.GoogleSites)
    assert(mode == ApexMode.GoogleOrigin)
    assert(Names.httpsSetting(alwaysUseHttps = false, mode) == "on")
    assert(Names.apexAndWwwRecords("sample.test", "ghs.googlehosted.com", proxied = false, mode) == Seq(
      Record.A("@", "192.0.2.1", orangeCloud = true, replace = true),
      Record.Cname("www", "ghs.googlehosted.com", orangeCloud = false)
    ))
    assert(Names.replaceCnamePulumiName("sample.test", "@") == "dnsRecord:sample.test-A-@")
    assert(Names.replaceCnameAlias("sample.test", "@") == "dnsRecord:sample.test-CNAME-@")
    // www is not replaceCname, so record calls dnsRecordPulumiName.
    assert(Names.dnsRecordPulumiName("sample.test", "CNAME", "www") == "dnsRecord:sample.test-CNAME-www")
    assert(Names.hostRedirectFor("sample.test", "ghs.googlehosted.com", mode) ==
      Some(Names.HostRedirect(Seq("sample.test"), "www.sample.test")))
    assert(Names.hostRuleDescription(Seq("sample.test"), "www.sample.test") == "sample.test -> www.sample.test")
    assert(Names.hostRulesetDescription("sample.test", "www.sample.test") == "sample.test -> www.sample.test")
    assertExtra("sample.test", "games", "c.storage.googleapis.com", "dnsRecord:sample.test-CNAME-games")
    assertExtra("sample.test", "treasure-hunt", "c.storage.googleapis.com", "dnsRecord:sample.test-CNAME-treasure-hunt")
    assertExtra(
      "sample.test",
      "blog",
      "blog.example.test.ghs.googlehosted.com",
      "dnsRecord:sample.test-CNAME-blog"
    )

  test("mixed example.test and archive.test extra CNAMEs: bucket targets are proxied"):
    assert(Names.bucketCname == "c.storage.googleapis.com")
    val podvalMode = Web.apexMode(Web.GitHubPages("site.example.test"))
    assert(podvalMode == ApexMode.Ordinary)
    assert(Names.httpsSetting(alwaysUseHttps = true, podvalMode) == "on")
    assert(Names.httpsSetting(alwaysUseHttps = false, podvalMode) == "off")
    assert(Names.apexAndWwwRecords("example.test", "site.example.test", proxied = true, podvalMode) == Seq(
      Record.Cname("@", "www.example.test", orangeCloud = true),
      Record.Cname("www", "site.example.test", orangeCloud = true)
    ))
    assert(Names.dnsRecordPulumiName("example.test", "CNAME", "@") == "dnsRecord:example.test-CNAME-@")
    assert(Names.dnsRecordPulumiName("example.test", "CNAME", "www") == "dnsRecord:example.test-CNAME-www")
    assert(Names.hostRedirectFor("example.test", "site.example.test", podvalMode).isEmpty)
    val googleHosted = "ghs.googlehosted.com"
    assertExtra("example.test", "calendar", googleHosted, "dnsRecord:example.test-CNAME-calendar")
    assertExtra("example.test", "docs", googleHosted, "dnsRecord:example.test-CNAME-docs")
    assertExtra("example.test", "drive", googleHosted, "dnsRecord:example.test-CNAME-drive")
    assertExtra("example.test", "email", googleHosted, "dnsRecord:example.test-CNAME-email")
    assertExtra("example.test", "groups", googleHosted, "dnsRecord:example.test-CNAME-groups")
    assertExtra("example.test", "hangouts", googleHosted, "dnsRecord:example.test-CNAME-hangouts")
    assertExtra("example.test", "mail", googleHosted, "dnsRecord:example.test-CNAME-mail")
    assertExtra("example.test", "sheets", googleHosted, "dnsRecord:example.test-CNAME-sheets")
    assertExtra("example.test", "slides", googleHosted, "dnsRecord:example.test-CNAME-slides")
    assertExtra(
      "example.test",
      "_acme-challenge.ha",
      "_acme-challenge.app.example.test",
      "dnsRecord:example.test-CNAME-_acme-challenge.ha"
    )
    assertExtra(
      "example.test",
      "ha",
      "app.example.test",
      "dnsRecord:example.test-CNAME-ha"
    )
    assertExtra("example.test", "dub", "site.example.test", "dnsRecord:example.test-CNAME-dub")
    assertExtra("example.test", "nina", "ghs.google.com", "dnsRecord:example.test-CNAME-nina")
    assertExtra("example.test", "ssh", "host.example.test", "dnsRecord:example.test-CNAME-ssh")
    assertExtra("example.test", "sds", "host.example.test", "dnsRecord:example.test-CNAME-sds")

    val alterRebbeMode = Web.apexMode(Web.GitHubPages("docs.example.test"))
    assert(alterRebbeMode == ApexMode.Ordinary)
    assert(Names.apexAndWwwRecords("archive.test", "docs.example.test", proxied = true, alterRebbeMode) == Seq(
      Record.Cname("@", "www.archive.test", orangeCloud = true),
      Record.Cname("www", "docs.example.test", orangeCloud = true)
    ))
    assert(Names.hostRedirectFor("archive.test", "docs.example.test", alterRebbeMode).isEmpty)
    assertExtra("archive.test", "app", googleHosted, "dnsRecord:archive.test-CNAME-app")
    assertExtra("archive.test", "store", "c.storage.googleapis.com", "dnsRecord:archive.test-CNAME-store")
    assertExtra("archive.test", "facsimiles", "c.storage.googleapis.com", "dnsRecord:archive.test-CNAME-facsimiles")

  test("Web selects the apex mode and unproxied ordinary records"):
    assert(Web.apexMode(Web.Alias("ghs.googlehosted.com")) == ApexMode.Alias)
    assert(Web.apexMode(Web.GoogleSites) == ApexMode.GoogleOrigin)
    val ordinary = Web.GitHubPages("blog.example.test.ghs.googlehosted.com", proxied = false, alwaysUseHttps = false)
    val ordinaryMode = Web.apexMode(ordinary)
    assert(ordinaryMode == ApexMode.Ordinary)
    assert(Names.httpsSetting(alwaysUseHttps = false, ordinaryMode) == "off")
    assert(Names.apexAndWwwRecords(
      "sample.test",
      "blog.example.test.ghs.googlehosted.com",
      proxied = false,
      ordinaryMode
    ) == Seq(
      Record.Cname("@", "www.sample.test", orangeCloud = false),
      Record.Cname("www", "blog.example.test.ghs.googlehosted.com", orangeCloud = false)
    ))

  test("replaceCname selects the alias options; a plain CNAME does not"):
    val alias = Names.apexAndWwwRecords("alias.test", "www.example.test", proxied = false, ApexMode.Alias)
    assert(alias.forall(_.replaceCname))
    assert(alias.map(spec => Names.replaceCnameAlias("alias.test", spec.name)) == Seq(
      "dnsRecord:alias.test-CNAME-@",
      "dnsRecord:alias.test-CNAME-www"
    ))
    val google = Names.apexAndWwwRecords(
      "sample.test",
      Names.googleHostedCname,
      proxied = false,
      ApexMode.GoogleOrigin
    )
    assert(google.map(_.replaceCname) == Seq(true, false))
    assert(Names.replaceCnameAlias("sample.test", "@") == "dnsRecord:sample.test-CNAME-@")
    val ordinary = Names.apexAndWwwRecords("example.test", "site.example.test", proxied = true, ApexMode.Ordinary)
    assert(ordinary.forall(spec => !spec.replaceCname))
    assert(!Names.extraCname("nina", "ghs.google.com").replaceCname)
    assert(!Names.extraCname("blog", "blog.example.test.ghs.googlehosted.com").replaceCname)

  test("grok-bot key names for example-infra"):
    assert(Names.serviceAccountPulumiName("grok-bot", "example-infra") == "serviceAccount:grok-bot@example-infra")
    assert(Names.serviceAccountKeyAdminName("serviceAccount:grok-bot@example-infra", "terraform") ==
      "serviceAccount:grok-bot@example-infra/keyAdmin:terraform")
    assert(Names.serviceAccountKeyName("serviceAccount:grok-bot@example-infra") ==
      "serviceAccount:grok-bot@example-infra-key")
    assert(Names.serviceAccountMemberName("grok-bot", "example-infra") ==
      "serviceAccount:grok-bot@example-infra.iam.gserviceaccount.com")

  test("grok-bot read-only organization roles and state-bucket objectViewer"):
    val podval = Names.serviceAccountPulumiName("grok-bot", "example-infra")
    assert(Names.organizationIamName(podval, "browser") ==
      "serviceAccount:grok-bot@example-infra/role:browser")
    assert(Names.organizationIamName(podval, "iam.securityReviewer") ==
      "serviceAccount:grok-bot@example-infra/role:iam.securityReviewer")
    assert(Names.organizationIamName(podval, "iam.serviceAccountViewer") ==
      "serviceAccount:grok-bot@example-infra/role:iam.serviceAccountViewer")
    assert(Names.organizationIamName(podval, "serviceusage.serviceUsageViewer") ==
      "serviceAccount:grok-bot@example-infra/role:serviceusage.serviceUsageViewer")
    assert(Names.organizationIamName(podval, "billing.viewer") ==
      "serviceAccount:grok-bot@example-infra/role:billing.viewer")
    assert(Names.organizationIamName(podval, "storage.bucketViewer") ==
      "serviceAccount:grok-bot@example-infra/role:storage.bucketViewer")
    assert(Names.iamRole("browser") == "roles/browser")
    assert(Names.iamRole("iam.securityReviewer") == "roles/iam.securityReviewer")
    assert(Names.iamRole("iam.serviceAccountViewer") == "roles/iam.serviceAccountViewer")
    assert(Names.iamRole("serviceusage.serviceUsageViewer") == "roles/serviceusage.serviceUsageViewer")
    assert(Names.iamRole("billing.viewer") == "roles/billing.viewer")
    assert(Names.iamRole("storage.bucketViewer") == "roles/storage.bucketViewer")
    assert(Names.bucketIamName("state.example.test", podval, "storage.objectViewer") ==
      "state.example.test/serviceAccount:grok-bot@example-infra/role:storage.objectViewer")
    assert(Names.bucketIamName(
      "state.other.test",
      Names.serviceAccountPulumiName("grok-bot", "other-infra"),
      "storage.objectViewer"
    ) == "state.other.test/serviceAccount:grok-bot@other-infra/role:storage.objectViewer")
    assert(Names.bucketIamName(
      "state.sample.test",
      Names.serviceAccountPulumiName("grok-bot", "sample-infra"),
      "storage.objectViewer"
    ) == "state.sample.test/serviceAccount:grok-bot@sample-infra/role:storage.objectViewer")
    assert(Names.iamRole("storage.objectViewer") == "roles/storage.objectViewer")

  test("group, project, and service logical names"):
    assert(Names.mailbox("info", "sample.test") == "info@sample.test")
    assert(Names.groupPulumiName("info@sample.test") == "group:info@sample.test")
    assert(Names.userResourceName("ada", "sample.test") == "user:ada@sample.test")
    assert(Names.groupMembershipName("info@sample.test", "user:ada@sample.test") ==
      "group:info@sample.test/user:ada@sample.test")
    assert(Names.mailbox("gcp-organization-admins", "example.test") == "gcp-organization-admins@example.test")
    assert(Names.groupPulumiName("gcp-organization-admins@example.test") == "group:gcp-organization-admins@example.test")
    assert(Names.mailbox("classroom_teachers", "example.test") == "classroom_teachers@example.test")
    assert(Names.projectPulumiName("example-infra") == "project:example-infra")
    assert(Names.projectPulumiName("sample-firebase") == "project:sample-firebase")
    assert(Names.projectPulumiName("sample-games") == "project:sample-games")
    assert(Names.projectServiceName("example-infra", "cloudidentity") == "project:example-infra/service:cloudidentity")
    assert(Names.projectServiceName("sample-firebase", "identitytoolkit") ==
      "project:sample-firebase/service:identitytoolkit")

  test("registration order does not include Zone"):
    import ZoneStep.*
    // Verifications register inside Mail. This sequence does not grow for them.
    assert(Names.registrationOrder == Seq(
      Mail, ExtraCnames, ApexAndWww, AlwaysHttps, MinTls, Ssl, Dnssec, Caa, Redirects
    ))
    assert(Web.apexMode(Web.Alias("www.example.test")) == ApexMode.Alias)
    assert(Web.apexMode(Web.GoogleSites) == ApexMode.GoogleOrigin)
    assert(Web.www(Web.GoogleSites) == Names.googleHostedCname)
    assert(Web.proxied(Web.GoogleSites) == false)
    assert(Web.alwaysUseHttps(Web.Alias("www.example.test")) == false)
    val ghPages = Web.GitHubPages("example.github.io")
    assert(Web.apexMode(ghPages) == ApexMode.Ordinary)
    assert(Web.www(ghPages) == "example.github.io")
    assert(Web.proxied(ghPages) == true)
    assert(Web.alwaysUseHttps(ghPages) == true)

  test("mail: DKIM zones keep the caller text; the others refuse spoofing"):
    val caller = """"v=DKIM1; k=rsa; p=abc" "def""""
    assert(Names.mailRecords("example.test", Some(caller)) == Seq(
      Record.Txt("@", """"v=spf1 include:_spf.google.com ~all"""", alias = Some("dnsRecord:example.test-TXT-example.test")),
      Record.Txt("google._domainkey", caller),
      Record.Mx("@", "smtp.google.com", 1),
      Record.Txt("_dmarc", """"v=DMARC1; p=none"""")
    ))
    assert(Names.mailRecords("other.test", Some(caller))(1).content == caller)
    assert(Names.mailRecords("sample.test", Some(caller))(1).content == caller)
    val refused = Seq(
      Record.Txt("@", """"v=spf1 -all"""", alias = Some("dnsRecord:alias.test-TXT-alias.test")),
      Record.Mx("@", ".", 0),
      Record.Txt("_dmarc", """"v=DMARC1; p=reject"""")
    )
    assert(Names.mailRecords("alias.test", None) == refused)
    assert(Names.mailRecords("worlds.test", None).map(_.content) == refused.map(_.content))
    assert(Names.mailRecords("archive.test", None).map(_.content) == refused.map(_.content))
    assert(Names.mailRecords("books.test", None).map(_.name) == Seq("@", "@", "_dmarc"))
    assert(Names.mailRecords("books.test", None).map(_.typ) == Seq("TXT", "MX", "TXT"))

  test("no verifications leaves mail records identical"):
    val caller = """"v=DKIM1; k=rsa; p=abc" "def""""
    assert(Names.mailRecords("example.test", Some(caller), Seq.empty) == Names.mailRecords("example.test", Some(caller)))
    assert(Names.mailRecords("other.test", Some(caller), Seq.empty) == Names.mailRecords("other.test", Some(caller)))
    assert(Names.mailRecords("sample.test", Some(caller), Seq.empty) == Names.mailRecords("sample.test", Some(caller)))
    assert(Names.mailRecords("alias.test", None, Seq.empty) == Names.mailRecords("alias.test", None))
    assert(Names.mailRecords("worlds.test", None, Seq.empty) == Names.mailRecords("worlds.test", None))
    assert(Names.mailRecords("archive.test", None, Seq.empty) == Names.mailRecords("archive.test", None))
    assert(Names.mailRecords("books.test", None, Seq.empty) == Names.mailRecords("books.test", None))
    assert(Names.mailRecords("example.test", Some(caller)).forall(_.pulumiSuffix.isEmpty))
    assert(Names.mailRecords("alias.test", None).forall(_.pulumiSuffix.isEmpty))

  test("SPF and an apex verification TXT coexist under distinct Pulumi names"):
    val token = "google-site-verification=synthetic-token"
    val id = "76a53435"
    assert(Names.verificationId(token) == id)
    assert(Names.quoteTxt("v=spf1 include:_spf.google.com ~all") == """"v=spf1 include:_spf.google.com ~all"""")
    assert(Names.quoteTxt("v=spf1 -all") == """"v=spf1 -all"""")
    assert(Names.quoteTxt("v=DMARC1; p=none") == """"v=DMARC1; p=none"""")
    assert(Names.quoteTxt("v=DMARC1; p=reject") == """"v=DMARC1; p=reject"""")
    assert(Names.quoteTxt(token) == """"google-site-verification=synthetic-token"""")
    val caller = """"v=DKIM1; k=rsa; p=abc" "def""""
    val domain = "sample.test"
    val mail = Names.mailRecords(domain, Some(caller))
    val withVerification = Names.mailRecords(domain, Some(caller), Seq(token))
    assert(withVerification.dropRight(1) == mail)
    val spf = withVerification.head
    assert(spf == Record.Txt("@", """"v=spf1 include:_spf.google.com ~all"""", alias = Some("dnsRecord:sample.test-TXT-sample.test")))
    assert(spf.pulumiSuffix.isEmpty)
    assert(spf.name == Names.apexDnsName)
    // record's unsuffixed branch calls the 3-arg dnsRecordPulumiName. The alias is the old name.
    assert(Names.dnsRecordPulumiName(domain, spf.typ, spf.name) == "dnsRecord:sample.test-TXT-@")
    assert(spf.pulumiAlias == Some(Names.legacyApexTxtPulumiName(domain)))
    assert(Names.legacyApexTxtPulumiName(domain) == "dnsRecord:sample.test-TXT-sample.test")
    val verification = withVerification.last
    assert(verification == Record.Txt("@", """"google-site-verification=synthetic-token"""", suffix = Some(id), alias = Some("dnsRecord:sample.test-TXT-sample.test-76a53435")))
    // record's suffix branch calls the 4-arg dnsRecordPulumiName. The 3-arg form stays SPF.
    assert(Names.dnsRecordPulumiName(domain, verification.typ, verification.name, id) ==
      "dnsRecord:sample.test-TXT-@-76a53435")
    assert(verification.pulumiAlias == Some(Names.legacyApexTxtPulumiName(domain, id)))
    assert(Names.legacyApexTxtPulumiName(domain, id) == "dnsRecord:sample.test-TXT-sample.test-76a53435")
    assert(Names.dnsRecordPulumiName(domain, verification.typ, verification.name, id) !=
      Names.dnsRecordPulumiName(domain, spf.typ, spf.name))
    assert(Names.legacyApexTxtPulumiName("example.test", id) ==
      "dnsRecord:example.test-TXT-example.test-76a53435")
    assert(Names.legacyApexTxtPulumiName("other.test", id) ==
      "dnsRecord:other.test-TXT-other.test-76a53435")
    val other = "google-site-verification=other-token"
    assert(Names.verificationId(other) != id)
    val both = Names.mailRecords(domain, Some(caller), Seq(token, other))
    assert(both.take(mail.length) == mail)
    assert(both.map(_.pulumiSuffix) == Seq(
      None, None, None, None, Some(id), Some(Names.verificationId(other))
    ))

  test("verification TXT is emitted when the zone has no Workspace mail"):
    val token = "google-site-verification=synthetic-token"
    val domain = "worlds.test"
    val refused = Names.mailRecords(domain, None)
    val withVerification = Names.mailRecords(domain, None, Seq(token))
    assert(withVerification.dropRight(1) == refused)
    assert(refused.map(_.name) == Seq("@", "@", "_dmarc"))
    assert(refused.map(_.typ) == Seq("TXT", "MX", "TXT"))
    assert(refused.head.pulumiAlias == Some(Names.legacyApexTxtPulumiName(domain)))
    assert(refused.map(_.content) == Seq(""""v=spf1 -all"""", ".", """"v=DMARC1; p=reject""""))
    assert(refused(1).priority == Some(0))
    val verification = withVerification.last
    assert(verification.name == "@")
    assert(verification.typ == "TXT")
    assert(verification.content == """"google-site-verification=synthetic-token"""")
    assert(verification.proxied == false)
    assert(verification.replaceCname == false)
    assert(verification.pulumiSuffix == Some("76a53435"))
    assert(verification.pulumiAlias == Some("dnsRecord:worlds.test-TXT-worlds.test-76a53435"))
    assert(Names.dnsRecordPulumiName(domain, "TXT", "@", "76a53435") ==
      "dnsRecord:worlds.test-TXT-@-76a53435")
    assert(Names.legacyApexTxtPulumiName(domain, "76a53435") ==
      "dnsRecord:worlds.test-TXT-worlds.test-76a53435")
    assert(Names.legacyApexTxtPulumiName(domain, "76a53435") !=
      Names.dnsRecordPulumiName(domain, "TXT", "@"))

  test("DMARC policy is configurable and defaults stay p=none / p=reject"):
    val caller = """"v=DKIM1; k=rsa; p=abc" "def""""
    assert(Names.defaultDmarcPolicy(dkim = true) == DnsZone.DmarcPolicy.None())
    assert(Names.defaultDmarcPolicy(dkim = false) == DnsZone.DmarcPolicy.Reject())
    assert(Names.dmarcTxt(DnsZone.DmarcPolicy.None()) == """"v=DMARC1; p=none"""")
    assert(Names.dmarcTxt(DnsZone.DmarcPolicy.Reject()) == """"v=DMARC1; p=reject"""")
    assert(Names.dmarcTxt(DnsZone.DmarcPolicy.Quarantine()) == """"v=DMARC1; p=quarantine"""")
    assert(Names.dmarcTxt(DnsZone.DmarcPolicy.None("reports@example.test")) ==
      """"v=DMARC1; p=none; rua=mailto:reports@example.test"""")
    assert(Names.dmarcTxt(DnsZone.DmarcPolicy.None(Seq("reports@example.test", "dmarc@alias.test"))) ==
      """"v=DMARC1; p=none; rua=mailto:reports@example.test,mailto:dmarc@alias.test"""")
    val emptyList = intercept[IllegalArgumentException] {
      Names.dmarcTxt(DnsZone.DmarcPolicy.None(Seq.empty))
    }
    assert(emptyList.getMessage == "DMARC rua mailbox list is empty")
    val workspace = Names.mailRecords("example.test", Some(caller), dmarc = Some(DnsZone.DmarcPolicy.Reject()))
    assert(workspace.last.content == """"v=DMARC1; p=reject"""")
    assert(workspace(2).content == "smtp.google.com")
    val refused = Names.mailRecords(
      "alias.test",
      None,
      dmarc = Some(DnsZone.DmarcPolicy.Quarantine("dmarc@alias.test"))
    )
    assert(refused.last.content == """"v=DMARC1; p=quarantine; rua=mailto:dmarc@alias.test"""")
    assert(refused(1) == Record.Mx("@", ".", 0))
    val emptyRua = intercept[IllegalArgumentException] {
      Names.dmarcTxt(DnsZone.DmarcPolicy.None(Seq("")))
    }
    assert(emptyRua.getMessage == "DMARC rua mailbox is empty")
    Seq(
      "mailto:reports@example.test",
      "MAILTO:reports@example.test",
      "reports@example.test,dmarc@alias.test",
      "reports@example.test!10m",
      "reports@example.test; p=none",
      " reports@example.test"
    ).foreach { mailbox =>
      val failure = intercept[IllegalArgumentException] {
        Names.dmarcTxt(DnsZone.DmarcPolicy.None(Seq(mailbox)))
      }
      assert(failure.getMessage == s"DMARC rua mailbox is not an address: $mailbox")
    }
    val duplicateRua = intercept[IllegalArgumentException] {
      Names.dmarcTxt(DnsZone.DmarcPolicy.None(Seq("reports@example.test", "Reports@example.test")))
    }
    assert(duplicateRua.getMessage == "duplicate DMARC rua mailbox Reports@example.test")

  test("every zone: min TLS 1.2, SSL full, DNSSEC active, CAA flags 0 and ttl 1"):
    assert(Names.minTlsSettingId == "min_tls_version")
    assert(Names.minTlsValue == "1.2")
    assert(Names.sslSettingId == "ssl")
    assert(Names.sslValue == "full")
    assert(Names.alwaysUseHttpsSettingId == "always_use_https")
    assert(Names.dnssecStatus == "active")
    assert(Names.caaFlags == 0)
    assert(Names.cloudflareAutomaticTtl == 1)
    assert(Names.caaDnsName == "@")
    assert(Names.caaPairs == Seq(
      "issue" -> "pki.goog",
      "issue" -> "letsencrypt.org",
      "issuewild" -> "pki.goog",
      "issuewild" -> "letsencrypt.org"
    ))
    assert(Names.caaPairs.map { (tag, ca) =>
      Names.caaPulumiName("example.test", tag, ca)
    } == Seq(
      "dnsRecord:example.test-CAA-issue-pki.goog",
      "dnsRecord:example.test-CAA-issue-letsencrypt.org",
      "dnsRecord:example.test-CAA-issuewild-pki.goog",
      "dnsRecord:example.test-CAA-issuewild-letsencrypt.org"
    ))

  test("books.test path rule is before any host rule, and there is no host rule"):
    val domain = "books.test"
    val mode = Web.apexMode(Web.GitHubPages("docs.example.test"))
    assert(mode == ApexMode.Ordinary)
    assert(Names.hostRedirectFor(domain, "docs.example.test", mode).isEmpty)
    val path = "/book.pdf"
    val to = "https://www.books.test/book/book.pdf"
    assert(Names.pathRuleDescription(path, to) == "/book.pdf -> https://www.books.test/book/book.pdf")
    assert(Names.redirectRulesInOrder(Seq(path), None) == Seq(path))
    assert(Names.pathRulesetDescription(domain) == "books.test path redirects")
    assert(Names.rulesetDescription(None, Some(Names.pathRulesetDescription(domain))) ==
      "books.test path redirects")
    assert(Names.redirectRulesInOrder(Seq(path), Some("host")) == Seq(path, "host"))
    val hostNote = "alias.test -> www.example.test"
    assert(Names.rulesetDescription(Some(hostNote), Some("alias.test path redirects")) ==
      "alias.test -> www.example.test; alias.test path redirects")

  test("duplicate CNAME labels and apex labels fail before a zone is built"):
    val duplicate = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("ha" -> "a.example.test", "ha" -> "b.example.test"), dkim = false)
    }
    assert(duplicate.getMessage == "duplicate CNAME label ha in zone example.test")
    val apex = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("www" -> "site.example.test"), dkim = false)
    }
    assert(apex.getMessage == "CNAME label www is already used by the apex records in zone example.test")
    val at = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("@" -> "site.example.test"), dkim = false)
    }
    assert(at.getMessage == "CNAME label @ is already used by the apex records in zone example.test")
    Names.rejectDuplicateCnames("example.test", Seq("ha" -> "app.example.test"), dkim = false)

  test("mail labels and mixed-case CNAME labels fail before a zone is built"):
    val dmarc = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("_dmarc" -> "a.example.test"), dkim = false)
    }
    assert(dmarc.getMessage == "CNAME label _dmarc is already used by the mail records in zone example.test")
    Names.rejectDuplicateCnames(
      "example.test",
      Seq("google._domainkey" -> "a.example.test"),
      dkim = false
    )
    val dkimLabel = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("google._domainkey" -> "a.example.test"), dkim = true)
    }
    assert(dkimLabel.getMessage ==
      "CNAME label google._domainkey is already used by the mail records in zone example.test")
    val mixed = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames(
        "example.test",
        Seq("Docs" -> "a.example.test", "docs" -> "b.example.test"),
        dkim = false
      )
    }
    assert(mixed.getMessage == "CNAME label Docs is not lowercase in zone example.test")
    val www = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("WWW" -> "site.example.test"), dkim = false)
    }
    assert(www.getMessage == "CNAME label WWW is not lowercase in zone example.test")
    val dmarcCase = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("_DMARC" -> "a.example.test"), dkim = false)
    }
    assert(dmarcCase.getMessage == "CNAME label _DMARC is not lowercase in zone example.test")
    val dkimCase = intercept[IllegalArgumentException] {
      Names.rejectDuplicateCnames("example.test", Seq("Google._Domainkey" -> "a.example.test"), dkim = true)
    }
    assert(dkimCase.getMessage == "CNAME label Google._Domainkey is not lowercase in zone example.test")

    val claims = Names.CnameClaims("example.test", Seq("ha"), dkim = false)
    val dmarcClaim = intercept[IllegalArgumentException](claims.claim("_dmarc"))
    assert(dmarcClaim.getMessage == "proxied CNAME label _dmarc is already used in zone example.test")
    claims.claim("google._domainkey")
    val withDkim = Names.CnameClaims("example.test", Seq("ha"), dkim = true)
    val dkimClaim = intercept[IllegalArgumentException](withDkim.claim("google._domainkey"))
    assert(dkimClaim.getMessage ==
      "proxied CNAME label google._domainkey is already used in zone example.test")
    val mixedClaim = intercept[IllegalArgumentException](claims.claim("Gramps"))
    assert(mixedClaim.getMessage == "CNAME label Gramps is not lowercase in zone example.test")
    val extraMixed = intercept[IllegalArgumentException] {
      Names.CnameClaims("example.test", Seq("Ha"), dkim = false)
    }
    assert(extraMixed.getMessage == "CNAME label Ha is not lowercase in zone example.test")

  test("identical verification ids fail and a proxied CNAME cannot reuse a label"):
    val token = "google-site-verification=synthetic-token"
    val duplicated = intercept[IllegalArgumentException] {
      Names.rejectDuplicateVerifications("example.test", Seq(token, token))
    }
    assert(duplicated.getMessage == "duplicate verification id 76a53435 in zone example.test")
    Names.rejectDuplicateVerifications("example.test", Seq(token, "google-site-verification=other"))
    val claims = Names.CnameClaims("example.test", Seq("ha"), dkim = false)
    val taken = intercept[IllegalArgumentException](claims.claim("ha"))
    assert(taken.getMessage == "proxied CNAME label ha is already used in zone example.test")
    val www = intercept[IllegalArgumentException](claims.claim("www"))
    assert(www.getMessage == "proxied CNAME label www is already used in zone example.test")
    claims.claim("app")
    val again = intercept[IllegalArgumentException](claims.claim("app"))
    assert(again.getMessage == "proxied CNAME label app is already used in zone example.test")

  test("gcp:project must equal the program infra project id"):
    assert(Names.requireInfraProjectId("example-infra", "example-infra") == "example-infra")
    val mismatch = intercept[IllegalArgumentException] {
      Names.requireInfraProjectId("other-infra", "example-infra")
    }
    assert(mismatch.getMessage ==
      "gcp:project is 'other-infra' but this program's infra project id is 'example-infra'")

  test("a person is one group membership; owners stay ahead of managers and members"):
    val ada = User("ada", "example.test")
    val grace = User("grace", "example.test")
    val alan = User("alan", "example.test")
    assert(User.groupPeople(Seq(ada), Seq.empty, Seq(grace)) == Seq(
      (ada, true, false),
      (grace, false, false)
    ))
    assert(User.groupPeople(Seq(ada), Seq.empty, Seq(ada, grace)) == Seq(
      (ada, true, false),
      (grace, false, false)
    ))
    assert(User.groupPeople(Seq(ada), Seq(ada, alan), Seq(grace, alan)) == Seq(
      (ada, true, true),
      (alan, false, true),
      (grace, false, false)
    ))
    assert(Names.groupMembershipRoles(owner = false, manager = false) == List("MEMBER"))
    assert(Names.groupMembershipRoles(owner = true, manager = false) == List("MEMBER", "OWNER"))
    assert(Names.groupMembershipRoles(owner = false, manager = true) == List("MEMBER", "MANAGER"))
    assert(Names.groupMembershipRoles(owner = true, manager = true) == List("MEMBER", "OWNER", "MANAGER"))
    assert(Names.objectViewerRole == "storage.objectViewer")
    assert(Names.objectAdminRole == "storage.objectAdmin")
    assert(Names.publicAccessPreventionInherited == "inherited")
    assert(Names.publicAccessPreventionEnforced == "enforced")
    assert(Names.publicAccessPrevention(isPublic = true) == "inherited")
    assert(Names.publicAccessPrevention(isPublic = false) == "enforced")
    assert(DnsZone.GOOGLEHOSTED == Names.googleHostedCname)
    assert(DnsZone.BUCKET == Names.bucketCname)

  test("bucket extra CNAMEs keep declaration order and Flexible SSL rule text"):
    val cnames = Seq(
      "games" -> Names.bucketCname,
      "blog" -> "blog.example.test.ghs.googlehosted.com",
      "treasure-hunt" -> Names.bucketCname
    )
    assert(Names.bucketCnameLabels(cnames) == Seq("games", "treasure-hunt"))
    assert(Names.bucketCnameHosts("sample.test", cnames) == Seq("games.sample.test", "treasure-hunt.sample.test"))
    assert(Names.bucketCnameLabels(Seq("calendar" -> Names.googleHostedCname)).isEmpty)
    assert(Names.bucketCnameHost("archive.test", "facsimiles") == "facsimiles.archive.test")
    assert(Names.hostMatchExpression(Seq("facsimiles.archive.test")) ==
      """(http.host eq "facsimiles.archive.test")""")
    assert(Names.bucketSslRuleDescription("facsimiles.archive.test") == "facsimiles.archive.test Flexible SSL")
    assert(Names.configRulesetDescription("archive.test") == "archive.test bucket website SSL")
    assert(Names.extraCname("games", Names.bucketCname).proxied)
    assert(!Names.extraCname("blog", "blog.example.test.ghs.googlehosted.com").proxied)

  private def assertExtra(domain: String, name: String, target: String, pulumiName: String): Unit =
    val spec = Names.extraCname(name, target)
    assert(spec == Record.Cname(name, target, orangeCloud = target == Names.bucketCname))
    assert(Names.dnsRecordPulumiName(domain, spec.typ, spec.name) == pulumiName)

  test("dnsRecordChoice locks the name arm and the options kind"):
    val domain = "example.test"
    val name = "@"
    val replaceAlias = Names.replaceCnameAlias(domain, name)
    val apex = Names.dnsRecordChoice(domain, name, replaceCname = true, pulumiSuffix = None, pulumiAlias = None)
    assert(apex.arm == DnsRecordNameArm.ReplaceCname)
    assert(apex.options == DnsRecordOptionsKind.ReplaceCnameOptions(replaceAlias))
    val apexAlias = Names.dnsRecordChoice(
      domain,
      name,
      replaceCname = true,
      pulumiSuffix = None,
      pulumiAlias = Some("dnsRecord:example.test-CNAME-@")
    )
    assert(apexAlias.arm == DnsRecordNameArm.ReplaceCname)
    assert(apexAlias.options == DnsRecordOptionsKind.ReplaceCnameOptions(replaceAlias))
    val apexSuffix = Names.dnsRecordChoice(
      domain,
      name,
      replaceCname = true,
      pulumiSuffix = Some("abcd1234"),
      pulumiAlias = None
    )
    assert(apexSuffix.arm == DnsRecordNameArm.ReplaceCname)
    assert(apexSuffix.options == DnsRecordOptionsKind.ReplaceCnameOptions(replaceAlias))
    val suffixedAlias = Names.dnsRecordChoice(
      domain,
      name,
      replaceCname = false,
      pulumiSuffix = Some("abcd1234"),
      pulumiAlias = Some("dnsRecord:example.test-TXT-example.test-abcd1234")
    )
    assert(suffixedAlias.arm == DnsRecordNameArm.Suffixed("abcd1234"))
    assert(suffixedAlias.options == DnsRecordOptionsKind.AliasOptions("dnsRecord:example.test-TXT-example.test-abcd1234"))
    val suffixed = Names.dnsRecordChoice(
      domain,
      name,
      replaceCname = false,
      pulumiSuffix = Some("abcd1234"),
      pulumiAlias = None
    )
    assert(suffixed.arm == DnsRecordNameArm.Suffixed("abcd1234"))
    assert(suffixed.options == DnsRecordOptionsKind.PlainOptions)
    val plainAlias = Names.dnsRecordChoice(
      domain,
      name,
      replaceCname = false,
      pulumiSuffix = None,
      pulumiAlias = Some("dnsRecord:example.test-TXT-example.test")
    )
    assert(plainAlias.arm == DnsRecordNameArm.Plain)
    assert(plainAlias.options == DnsRecordOptionsKind.AliasOptions("dnsRecord:example.test-TXT-example.test"))
    val plain = Names.dnsRecordChoice(domain, name, replaceCname = false, pulumiSuffix = None, pulumiAlias = None)
    assert(plain.arm == DnsRecordNameArm.Plain)
    assert(plain.options == DnsRecordOptionsKind.PlainOptions)
