package org.podval.tools.besom

import besom.{Config, Context, Output, Pulumi, Stack}

abstract class Main(
  domain: String,
  // Stays a String. All three stacks pass the same id as gcp:project. The grok-bot key
  // name uses it outside any flatMap so preview shows the key.
  infraProjectId: String,
  infraProjectName: String,
  stateBucketLocation: String,
  cloudFlareAccountId: String,
  billingAccountDisplayName: String = "My Billing Account",
  // None looks the account up by display name. Some is the billing account id.
  billingAccountId: Option[String] = None
):
  final def main(args: Array[String]): Unit = Pulumi.run(mainDo)

  private def mainDo(using ctx: Context): Stack =
    given gcp: Gcp = Gcp(
      domain = domain,
      billingAccountDisplayName = billingAccountDisplayName,
      givenBillingAccountId = billingAccountId,
      project = Config("gcp").requireString("project").map { configured =>
        Names.requireInfraProjectId(configured, infraProjectId)
      }
    )
    
    given cloudFlare: CloudFlare = CloudFlare(
      cloudFlareAccountId
    )

    // Checked here, on the value the stack returned, before Project registers a service.
    // The resource name is project:<id>/service:<name>, so a repeat would be a second URN.
    val services = infraProjectServiceNames
    Main.requireDistinctServices(services)

    val infraProject: Project = Project(
      id = infraProjectId,
      displayName = infraProjectName,
      services = services
    )

    val stateBucket: Bucket = Bucket(
      project = infraProject,
      name = s"state.$domain",
      location = stateBucketLocation
    )

    val terraformServiceAccount: ServiceAccount = ServiceAccount(
      project = infraProject,
      id = "terraform",
      displayName = "terraform",
      description = "Service Account for Pulumi",
      organizationRoles = terraformServiceAccountOrganizationRoles,
      projectRoles = Seq.empty
    )

    // Read-only identity for pulumi preview and preview --refresh.
    // Organization roles are grokBotServiceAccountOrganizationRoles, not the terraform list.
    // iam.serviceAccountViewer covers keys.get, so this account is not a key admin of itself.
    val grokBotServiceAccount: ServiceAccount = ServiceAccount(
      project = infraProject,
      id = "grok-bot",
      displayName = "Grok Bot",
      description = "Read-only service account for Grok Bot previews",
      organizationRoles = grokBotServiceAccountOrganizationRoles,
      projectRoles = Seq.empty
    )

    // terraform@ creates the key, so it keeps key admin. grok-bot does not.
    // credentials is a secret stack output (grokBotKey). The program does not write a file.
    val grokBotKey: ServiceAccountKey = ServiceAccountKey(
      accountPulumiName = Names.serviceAccountPulumiName("grok-bot", infraProjectId),
      account = grokBotServiceAccount.account,
      keyAdmins = Seq(
        "terraform" -> terraformServiceAccount.account
      )
    )

    // State objects only. storage.bucketViewer on the org covers bucket metadata.
    // Same BucketIam helper as a public objectViewer or a writer objectAdmin.
    val grokBotStateBucketRead = BucketIam(
      stateBucket,
      grokBotServiceAccount.account,
      Names.objectViewerRole
    )

    val adminsGroup: Group = Group(
      name = "gcp-organization-admins",
      displayName = "gcp-organization-admins",
      description = "Organization administrators have access to administer all resources belonging to the organization",
      owners = administrators,
      members = Seq.empty,
      organizationRoles = organizationAdminsGroupOrganizationRoles
    )

    // Stack receives these Outputs. One built inside flatMap stays in the graph only by being here.
    // Main calls WithResources once here, after groups() and dnsZones() have already run.
    // dnsZones runs before zeroTrust, so a tunnel can use the zone instance just built.
    // zeroTrust is appended. Registration of the resources above stays in this order.
    // resources() and zeroTrust() run once. A second call would construct another carrier
    // and register another URN for anything those sequences build.
    val zones: Seq[DnsZone] = dnsZones
    val ownResources: Seq[WithResources] = this.resources(infraProject)
    val trust: Seq[WithResources] = zeroTrust(zones)
    val exportCarriers: Seq[StackExports] =
      (ownResources ++ trust).collect { case carrier: StackExports => carrier }
    // Main.exportNames is the exports(...) list below. A carrier that reuses one fails here.
    Main.requireExportNames(Main.exportNames, exportCarriers.map(_.exportNames))
    val resources: Seq[Output[?]] = Seq(
      gcp.provider,
      cloudFlare.provider
    ) ++
    WithResources(
      Seq(
        stateBucket,
        infraProject,
        terraformServiceAccount,
        grokBotServiceAccount,
        grokBotKey,
        grokBotStateBucketRead,
        adminsGroup
      ) ++
      groups ++
      zones ++
      ownResources ++
      trust
    )

    additionalExports(StackExports.register(Stack(resources *)
      .exports(
        domain = gcp.domain,
        project = gcp.provider.project,
        org = gcp.orgId,
        billingAccount = gcp.billingAccountId,
        directoryCustomer = gcp.directoryCustomerId,
        cloudFlareAccount = cloudFlare.accountId,
        // Forces credentials, the privateKey map that decodes the JSON. Secret output.
        grokBotKey = grokBotKey.credentials
      ), exportCarriers))

  def administrators(using gcp: Gcp): Seq[User]

  // Shared infra-project APIs. A stack extends the list with
  // `super.infraProjectServiceNames ++ Seq(...)`.
  // requireDistinctServices rejects a repeated name before Project registers the services.
  def infraProjectServiceNames: Seq[String] = Main.defaultInfraProjectServiceNames

  // Shared terraform organization roles. A stack filters or replaces this list
  // (`super.terraformServiceAccountOrganizationRoles.filterNot(_ == "compute.admin")`).
  // Unprefixed; OrganizationIam calls Names.iamRole.
  def terraformServiceAccountOrganizationRoles: Seq[String] =
    Main.defaultTerraformServiceAccountOrganizationRoles

  // Read-only organization roles. A consumer overrides this the same way as the terraform list.
  // Unprefixed; OrganizationIam calls Names.iamRole. The state-bucket object read is not in this list.
  def grokBotServiceAccountOrganizationRoles: Seq[String] = Seq(
    "browser",
    "iam.securityReviewer",
    "iam.serviceAccountViewer",
    "serviceusage.serviceUsageViewer",
    "billing.viewer",
    "storage.bucketViewer"
  )

  def organizationAdminsGroupOrganizationRoles: Seq[String]
  
  def dnsZones(using
    ctx: Context,
    cloudFlare: CloudFlare
  ): Seq[DnsZone]

  // Tunnel, Access application, and the Google IdP. Default empty, so a stack that does
  // not publish a homelab app does not read googleOAuth config. Called with the zones
  // dnsZones just returned, after that call.
  def zeroTrust(zones: Seq[DnsZone])(using
    ctx: Context,
    cloudFlare: CloudFlare
  ): Seq[WithResources] = Seq.empty

  // Named stack outputs after the ones Main already exports and after StackExports
  // collected from resources and zeroTrust. Default leaves the stack unchanged.
  // An app's export names belong on a StackExports in that stack (cloudflaredGrampsToken),
  // not on a library resource. The values are secret Outputs, so Pulumi prints [secret]
  // unless `pulumi stack output --show-secrets` is asked for that name.
  def additionalExports(stack: Stack)(using ctx: Context): Stack = stack

  def groups(using
    ctx: Context,
    gcp: Gcp
  ): Seq[Group]

  // Stays Seq[WithResources] because AlterRebbe is a WithResources returning ProjectIam[ServiceAgent].
  // A ComponentResource parent would change every child URN.
  def resources(infraProject: Project)(using
    ctx: Context,
    gcp: Gcp
  ): Seq[WithResources]

object Main:
  // Keep in step with the exports(...) arguments in mainDo.
  private[besom] val exportNames: Seq[String] = Seq(
    "domain",
    "project",
    "org",
    "billingAccount",
    "directoryCustomer",
    "cloudFlareAccount",
    "grokBotKey"
  )

  private[besom] val defaultInfraProjectServiceNames: Seq[String] = Seq(
    "cloudbilling", // "Cloud Billing API"
    "cloudidentity",
    "cloudresourcemanager", // "Cloud Resource Manager API" for project operations
    "iam", // "Identity and Access Management (IAM) API" for Service Account creation
    "iamcredentials", // "IAM Service Account Credentials API"
    "logging",
    "monitoring",
    "serviceusage", // "Service Usage API" for listing/enabling/disabling services
    "storage",
    "storage-api",
    "storage-component"
  )

  private[besom] val defaultTerraformServiceAccountOrganizationRoles: Seq[String] = Seq(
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
  )

  // First repeated name, in list order. names.diff(distinct) is the multiset excess.
  private[besom] def requireDistinctServices(names: Seq[String]): Unit =
    val duplicate = names.diff(names.distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(s"duplicate infra project service: ${duplicate.head}")

  // reserved is exportNames. groups follow resources, then zeroTrust.
  // An empty name fails before a duplicate of that empty name would.
  private[besom] def requireExportNames(reserved: Seq[String], groups: Seq[Seq[String]]): Unit =
    val seen = reserved.foldLeft(Set.empty[String]) { (acc, name) =>
      if acc.contains(name) then throw IllegalArgumentException(s"duplicate stack export: $name")
      acc + name
    }
    groups.flatten.foldLeft(seen) { (acc, name) =>
      if name.isEmpty then throw IllegalArgumentException("stack export name is empty")
      if acc.contains(name) then throw IllegalArgumentException(s"duplicate stack export: $name")
      acc + name
    }
    ()
