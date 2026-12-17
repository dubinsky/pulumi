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

    val infraProject: Project = Project(
      id = infraProjectId,
      displayName = infraProjectName,
      services = infraProjectServiceNames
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
    val zones: Seq[DnsZone] = dnsZones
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
      this.resources(infraProject) ++
      zeroTrust(zones)
    )

    additionalExports(Stack(resources *)
      .exports(
        domain = gcp.domain,
        project = gcp.provider.project,
        org = gcp.orgId,
        billingAccount = gcp.billingAccountId,
        directoryCustomer = gcp.directoryCustomerId,
        cloudFlareAccount = cloudFlare.accountId,
        // Forces credentials, the privateKey map that decodes the JSON. Secret output.
        grokBotKey = grokBotKey.credentials
      ))

  def administrators(using gcp: Gcp): Seq[User]

  def infraProjectServiceNames: Seq[String]
  def terraformServiceAccountOrganizationRoles: Seq[String]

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

  // Named stack outputs on top of the ones Main already exports. Default leaves the
  // stack unchanged. A homelab stack exports the tunnel token and the origin app's
  // Google client here. The values are secret Outputs, so Pulumi prints [secret]
  // unless `pulumi stack output --show-secrets` is asked for that name.
  // Export names are chosen here, in the stack, because they name that app
  // (cloudflaredGrampsToken), not a library resource.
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
