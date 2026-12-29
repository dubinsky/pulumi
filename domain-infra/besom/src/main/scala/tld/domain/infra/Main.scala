package tld.domain.infra

import besom.Context
import org.podval.tools.besom.{BucketLocation, CloudflareAccountId, CloudFlare, DnsZone, Gcp, ProjectId, User, Web}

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
  override def administrators(using gcp: Gcp): Seq[User] = Seq(User("admin"))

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

  override def dnsZones(using
    ctx: Context,
    cloudFlare: CloudFlare
  ): Seq[DnsZone] = Seq(
    DnsZone(
      domain = "domain.tld",
      web = Web.GitHubPages("example.github.io")
    )
  )
