package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class StackExportsTest extends AnyFunSuite:
  test("default infra project services"):
    assert(Main.defaultInfraProjectServiceNames == Seq(
      "cloudbilling",
      "cloudidentity",
      "cloudresourcemanager",
      "iam",
      "iamcredentials",
      "logging",
      "monitoring",
      "serviceusage",
      "storage",
      "storage-api",
      "storage-component"
    ))
    Project.requireDistinctServices("example-infra", Main.defaultInfraProjectServiceNames)

  test("default Pulumi organization roles"):
    assert(Main.defaultPulumiServiceAccountOrganizationRoles == Seq(
      "billing.admin",
      "compute.admin",
      "iam.organizationRoleAdmin",
      "iam.serviceAccountAdmin",
      "managedidentities.admin",
      "resourcemanager.organizationAdmin",
      "resourcemanager.folderAdmin",
      "resourcemanager.projectCreator",
      "serviceusage.serviceUsageAdmin",
      "storage.admin"
    ))

  test("a repeated project service fails"):
    val failure = intercept[IllegalArgumentException] {
      Project.requireDistinctServices("sample-firebase", Seq("iam", "storage", "iam"))
    }
    assert(failure.getMessage == "duplicate service in project sample-firebase: iam")
    Project.requireDistinctServices("sample-firebase", Seq("iam", "storage"))

  test("Main export names are the built-in stack outputs"):
    assert(Main.exportNames == Seq(
      "domain",
      "project",
      "org",
      "billingAccount",
      "directoryCustomer",
      "cloudFlareAccount",
      "grokBotKey"
    ))

  test("export names reject empty, duplicates, and Main's own names"):
    Main.requireExportNames(Main.exportNames, Seq(Seq("cloudflaredGrampsToken")))
    Main.requireExportNames(Main.exportNames, Seq(Seq("a"), Seq("b")))
    val empty = intercept[IllegalArgumentException] {
      Main.requireExportNames(Main.exportNames, Seq(Seq("")))
    }
    assert(empty.getMessage == "stack export name is empty")
    val again = intercept[IllegalArgumentException] {
      Main.requireExportNames(Main.exportNames, Seq(Seq("token", "token")))
    }
    assert(again.getMessage == "duplicate stack export: token")
    val across = intercept[IllegalArgumentException] {
      Main.requireExportNames(Main.exportNames, Seq(Seq("token"), Seq("token")))
    }
    assert(across.getMessage == "duplicate stack export: token")
    val reserved = intercept[IllegalArgumentException] {
      Main.requireExportNames(Main.exportNames, Seq(Seq("grokBotKey")))
    }
    assert(reserved.getMessage == "duplicate stack export: grokBotKey")
