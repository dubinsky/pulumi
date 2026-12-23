package tld.domain.infra

import besom.Context
import org.podval.tools.besom.{BucketLocation, CloudflareAccountId, CloudFlare, DnsZone, Gcp, Group, Project, ProjectId, User, Web, WithResources}

// Subclass Main and fill the hooks. This object does not define main.
// Main.main is Pulumi.run, and application.mainClass names this object.
// The grok-bot credentials JSON is the secret stack output grokBotKey.
// The program does not write that file.
object Main extends org.podval.tools.besom.Main(
  domain = "domain.tld",
  infraProjectId = ProjectId("domain-infra"),
  infraProjectName = "Domain Cloud Infrastructure",
  stateBucketLocation = BucketLocation.UsEast1,
  cloudFlareAccountId = CloudflareAccountId("0123456789abcdef0123456789abcdef")
):
  override def administrators(using gcp: Gcp): Seq[User] = Seq(User.user("admin"))

  override val organizationAdminsGroupOrganizationRoles: Seq[String] = Seq(
    "billing.admin",
    "cloudasset.owner",
    "iam.organizationRoleViewer",
    "iam.serviceAccountAdmin",
    "iam.serviceAccountKeyAdmin",
    "oauthconfig.editor",
    "recommender.iamViewer",
    "recommender.projectUtilAdmin",
    "resourcemanager.organizationAdmin",
    "resourcemanager.projectCreator",
    "resourcemanager.projectDeleter",
    "resourcemanager.projectIamAdmin",
    "resourcemanager.projectUndeleter",
    "resourcemanager.projectMover",
    "serviceusage.apiKeysAdmin",
    "serviceusage.serviceUsageAdmin",
    "storage.admin"
  )

  // Main builds gcp-organization-admins. Additional groups go here.
  override def groups(using
    ctx: Context,
    gcp: Gcp
  ): Seq[Group] = Seq.empty

  override def dnsZones(using
    ctx: Context,
    cloudFlare: CloudFlare
  ): Seq[DnsZone] = Seq(
    DnsZone(
      domain = "domain.tld",
      web = Web.GitHubPages("example.github.io", proxied = true, alwaysUseHttps = true)
    )
  )

  // WithResources forces child Outputs, including one built inside flatMap.
  // A hand-built resource has to pass ResourceOptions.gcp() or ResourceOptions.cloudflare().
  // Those methods pin the provider with PluginVersions, an inline val. Besom rejects a runtime val
  // in CustomResourceOptions.
  override def resources(infraProject: Project)(using
    ctx: Context,
    gcp: Gcp
  ): Seq[WithResources] = Seq.empty
