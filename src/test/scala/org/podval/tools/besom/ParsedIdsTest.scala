package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class ParsedIdsTest extends AnyFunSuite:
  test("valid GCP and Cloudflare ids parse"):
    assert(ProjectId("example-infra").value == "example-infra")
    assert(ProjectId("other-infra").value == "other-infra")
    assert(ProjectId("sample-infra").value == "sample-infra")
    assert(ProjectId("archive-project-2").value == "archive-project-2")
    assert(ProjectId("sample-firebase").value == "sample-firebase")
    assert(ProjectId("sample-games").value == "sample-games")
    assert(ProjectId("domain-infra").value == "domain-infra")
    assert(ServiceAccountId("terraform").value == "terraform")
    assert(ServiceAccountId("grok-bot").value == "grok-bot")
    assert(ServiceAccountId("firebase-adminsdk-abc12").value == "firebase-adminsdk-abc12")
    assert(ServiceAccountId("treasure-hunt").value == "treasure-hunt")
    assert(CloudflareAccountId("0123456789abcdef0123456789abcdef").value ==
      "0123456789abcdef0123456789abcdef")
    assert(CloudflareAccountId("fedcba9876543210fedcba9876543210").value ==
      "fedcba9876543210fedcba9876543210")

  test("malformed GCP and Cloudflare ids fail at construction"):
    val project = intercept[IllegalArgumentException](ProjectId("Example"))
    assert(project.getMessage == "GCP project id is not valid: Example")
    val short = intercept[IllegalArgumentException](ProjectId("short"))
    assert(short.getMessage == "GCP project id is not valid: short")
    val account = intercept[IllegalArgumentException](ServiceAccountId("Bot"))
    assert(account.getMessage == "GCP service account id is not valid: Bot")
    val cloudflare = intercept[IllegalArgumentException](CloudflareAccountId("cloudflare-account-id"))
    assert(cloudflare.getMessage == "Cloudflare account id is not valid: cloudflare-account-id")
    val upper = intercept[IllegalArgumentException] {
      CloudflareAccountId("0123456789ABCDEF0123456789ABCDEF")
    }
    assert(upper.getMessage == "Cloudflare account id is not valid: 0123456789ABCDEF0123456789ABCDEF")
    val projectHyphen = intercept[IllegalArgumentException](ProjectId("example-"))
    assert(projectHyphen.getMessage == "GCP project id is not valid: example-")
    val accountHyphen = intercept[IllegalArgumentException](ServiceAccountId("grok-bot-"))
    assert(accountHyphen.getMessage == "GCP service account id is not valid: grok-bot-")

  test("Bucket.Access models private, public, and website buckets with at least one page"):
    assert(!Bucket.Access.Private.isPublic)
    assert(Bucket.Access.Private.websitePages.isEmpty)
    assert(Bucket.Access.Public.isPublic)
    assert(Bucket.Access.Public.websitePages.isEmpty)

    val notFound = Bucket.Access.Website(Bucket.Pages.NotFoundPage("404.html"))
    assert(notFound.isPublic)
    assert(notFound.websitePages.flatMap(_.mainPage).isEmpty)
    assert(notFound.websitePages.flatMap(_.notFound).contains("404.html"))

    val mainPage = Bucket.Access.Website(Bucket.Pages.MainPage("index.html"))
    assert(mainPage.isPublic)
    assert(mainPage.websitePages.flatMap(_.mainPage).contains("index.html"))
    assert(mainPage.websitePages.flatMap(_.notFound).isEmpty)

    val both = Bucket.Access.Website(Bucket.Pages.Both("index.html", "404.html"))
    assert(both.isPublic)
    assert(both.websitePages.flatMap(_.mainPage).contains("index.html"))
    assert(both.websitePages.flatMap(_.notFound).contains("404.html"))
