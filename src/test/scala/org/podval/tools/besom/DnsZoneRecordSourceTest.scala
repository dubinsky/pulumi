package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

import java.nio.file.{Files, Path}

final class DnsZoneRecordSourceTest extends AnyFunSuite:
  private val root: Path =
    Iterator.iterate(Path.of("").toAbsolutePath)(_.getParent)
      .takeWhile(_ != null)
      .find { dir =>
        Files.isRegularFile(dir.resolve("settings.gradle")) &&
        Files.isRegularFile(dir.resolve("src/main/scala/org/podval/tools/besom/DnsZone.scala"))
      }
      .getOrElse(throw IllegalStateException("pulumi checkout root was not found from " + Path.of("").toAbsolutePath))

  test("DnsZone validates path redirects before Zone and pathRedirectRule uses requirePathRedirect"):
    val source = Files.readString(root.resolve("src/main/scala/org/podval/tools/besom/DnsZone.scala"))
    val constructor = source.substring(0, source.indexOf("private val zone:"))
    assert(constructor.contains("Names.requirePathRedirect(domain, redirect.path, redirect.to, redirect.hosts)"))
    assert(constructor.contains("Hostname(spec.to)"))
    val ruleStart = source.indexOf("private def pathRedirectRule(")
    if ruleStart < 0 then fail("pathRedirectRule was not found")
    val ruleBody = source.substring(ruleStart, source.indexOf("private def redirectRule(hosts:", ruleStart))
    assert(ruleBody.contains("Names.requirePathRedirect(domain, redirect.path, redirect.to, redirect.hosts)"))
    assert(ruleBody.contains("Names.pathMatchExpression(hosts, redirect.path)"))
    assert(!ruleBody.contains("Names.pathRedirectHosts("))

  test("DnsZone.record calls dnsRecordChoice and maps each arm"):
    val source = Files.readString(root.resolve("src/main/scala/org/podval/tools/besom/DnsZone.scala"))
    val body = recordBody(source)
    assert(body.contains("Names.dnsRecordChoice(domain, name, replaceCname, pulumiSuffix, pulumiAlias)"))
    assert(!body.contains("adopted"))
    assert(count(body, "choice.options match") == 1)
    val optionsMatch = section(body, "choice.options match", "choice.arm match")
    assert(arm(optionsMatch, "DnsRecordOptionsKind.ReplaceCnameOptions(aliasName)").contains(
      "ResourceOptions.cloudflareReplaceCname(aliasName)"
    ))
    assert(arm(optionsMatch, "DnsRecordOptionsKind.AliasOptions(aliasName)").contains(
      "ResourceOptions.cloudflareAlias(aliasName)"
    ))
    val plainOptions = arm(optionsMatch, "DnsRecordOptionsKind.PlainOptions")
    assert(plainOptions.contains("ResourceOptions.cloudflare()"))
    assert(!arm(optionsMatch, "DnsRecordOptionsKind.ReplaceCnameOptions(aliasName)").contains("ResourceOptions.cloudflare()"))
    assert(!arm(optionsMatch, "DnsRecordOptionsKind.AliasOptions(aliasName)").contains("ResourceOptions.cloudflare()"))
    assert(count(body, "ResourceOptions.cloudflare()") == 1)
    val replaceArm = arm(body, "DnsRecordNameArm.ReplaceCname")
    assert(replaceArm.contains("Names.replaceCnamePulumiName(domain, name)"))
    assert(replaceArm.contains("opts = opts"))
    assert(!replaceArm.contains("dnsRecordPulumiName"))
    val suffixedArm = arm(body, "DnsRecordNameArm.Suffixed(suffix)")
    assert(suffixedArm.contains("Names.dnsRecordPulumiName(domain, typ, name, suffix)"))
    assert(suffixedArm.contains("opts = opts"))
    val plainArm = arm(body, "DnsRecordNameArm.Plain")
    assert(plainArm.contains("Names.dnsRecordPulumiName(domain, typ, name)"))
    assert(!plainArm.contains("Names.dnsRecordPulumiName(domain, typ, name, suffix)"))
    assert(plainArm.contains("opts = opts"))

  private def recordBody(source: String): String =
    val start = source.indexOf("replaceCname: Boolean = false")
    if start < 0 then fail("DnsZone.record with replaceCname was not found")
    val methodStart = source.lastIndexOf("private def record(", start)
    if methodStart < 0 then fail("private def record was not found")
    source.substring(methodStart)

  private def section(body: String, startToken: String, endToken: String): String =
    val start = body.indexOf(startToken)
    val end = body.indexOf(endToken)
    if start < 0 || end < 0 || end <= start then fail(s"section $startToken .. $endToken was not found")
    body.substring(start, end)

  private def arm(body: String, header: String): String =
    val start = body.indexOf(s"case $header")
    if start < 0 then fail(s"case $header was not found")
    val next = body.indexOf("case ", start + 5)
    if next < 0 then body.substring(start) else body.substring(start, next)

  private def count(body: String, token: String): Int =
    body.sliding(token.length).count(_ == token)
