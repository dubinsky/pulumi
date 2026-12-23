package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class ParsedIdsTest extends AnyFunSuite:
  test("live GCP and Cloudflare ids parse"):
    assert(ProjectId("podval-infra").value == "podval-infra")
    assert(ProjectId("opentorah-infra").value == "opentorah-infra")
    assert(ProjectId("cognomath-infra").value == "cognomath-infra")
    assert(ProjectId("alter-rebbe-2").value == "alter-rebbe-2")
    assert(ProjectId("cognomath-firebase").value == "cognomath-firebase")
    assert(ProjectId("cognomath-games").value == "cognomath-games")
    assert(ProjectId("domain-infra").value == "domain-infra")
    assert(ServiceAccountId("terraform").value == "terraform")
    assert(ServiceAccountId("grok-bot").value == "grok-bot")
    assert(ServiceAccountId("firebase-adminsdk-v1rxv").value == "firebase-adminsdk-v1rxv")
    assert(ServiceAccountId("treasure-hunt").value == "treasure-hunt")
    assert(CloudflareAccountId("b0a1107151bff605a741c02792bd405d").value ==
      "b0a1107151bff605a741c02792bd405d")
    assert(CloudflareAccountId("d69a5ee09b435e24288432ec02f45629").value ==
      "d69a5ee09b435e24288432ec02f45629")
    assert(CloudflareAccountId("ce01bf6f1763f386f0d2dc15af8b6a2e").value ==
      "ce01bf6f1763f386f0d2dc15af8b6a2e")
    assert(CloudflareAccountId("0123456789abcdef0123456789abcdef").value ==
      "0123456789abcdef0123456789abcdef")

  test("malformed GCP and Cloudflare ids fail at construction"):
    val project = intercept[IllegalArgumentException](ProjectId("Podval"))
    assert(project.getMessage == "GCP project id is not valid: Podval")
    val short = intercept[IllegalArgumentException](ProjectId("short"))
    assert(short.getMessage == "GCP project id is not valid: short")
    val account = intercept[IllegalArgumentException](ServiceAccountId("Bot"))
    assert(account.getMessage == "GCP service account id is not valid: Bot")
    val cloudflare = intercept[IllegalArgumentException](CloudflareAccountId("cloudflare-account-id"))
    assert(cloudflare.getMessage == "Cloudflare account id is not valid: cloudflare-account-id")
    val upper = intercept[IllegalArgumentException] {
      CloudflareAccountId("B0A1107151BFF605A741C02792BD405D")
    }
    assert(upper.getMessage == "Cloudflare account id is not valid: B0A1107151BFF605A741C02792BD405D")

  test("website pages require a public bucket and at least one page"):
    Bucket.requireWebsite("state.example.test", Bucket.Website.NoWebsite, isPublic = false)
    Bucket.requireWebsite(
      "facsimiles.example.test",
      Bucket.Website.Pages(notFoundPage = Some("404.html")),
      isPublic = true
    )
    Bucket.requireWebsite(
      "games.example.test",
      Bucket.Website.Pages(mainPageSuffix = Some("index.html")),
      isPublic = true
    )
    val privateSite = intercept[IllegalArgumentException] {
      Bucket.requireWebsite(
        "private.example.test",
        Bucket.Website.Pages(notFoundPage = Some("404.html")),
        isPublic = false
      )
    }
    assert(privateSite.getMessage == "website pages require a public bucket: private.example.test")
    val empty = intercept[IllegalArgumentException] {
      Bucket.requireWebsite("empty.example.test", Bucket.Website.Pages(), isPublic = true)
    }
    assert(empty.getMessage == "website bucket empty.example.test has no pages")
