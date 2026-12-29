package org.podval.tools.besom

import besom.Pulumi.PulumiInterpolationOps
import besom.{Context, Output}
import besom.api.gcp.cloudidentity.inputs.{GroupGroupKeyArgs, GroupMembershipPreferredMemberKeyArgs, GroupMembershipRoleArgs}
import besom.api.gcp.cloudidentity.{Group as GroupGCP, GroupArgs, GroupMembership, GroupMembershipArgs}

final class Group(
  name: String,
  description: String,
  displayName: Option[String] = None,
  owners: Seq[User] = Seq.empty,
  managers: Seq[User] = Seq.empty,
  members: Seq[User] = Seq.empty,
  organizationRoles: Seq[String] = Seq.empty
)(using ctx: Context, gcp: Gcp) extends WithResources:
  // pulumi import "gcp:cloudidentity/group:Group" "group:<group email>" "groups/<group id #>"
  // Note: for members - "memberships", unlike Terraform ids where "members" is used!
  // pulumi import "gcp:cloudidentity/groupMembership:GroupMembership" "group:<group email>/user:<email>" "groups/<group id #>/memberships/<user id #>"
  // Direct call, so the group registers when WithResources runs, after DnsZone.zone
  // registered during dnsZones(). A class-body GroupGCP would register every group earlier.
  // Reading `group` forces the same lazy val.
  val email: String = Names.mailbox(name, gcp.domain)
  val pulumiName: String = Names.groupPulumiName(email)

  lazy val group: Output[GroupGCP] =
    GroupGCP(
      Names.groupPulumiName(email),
      GroupArgs(
        displayName = displayName.getOrElse(name),
        description = description,
        groupKey = GroupGroupKeyArgs(id = email),
        labels = groupLabels,
        parent = pulumi"customers/${gcp.directoryCustomerId}"
      ),
      // ForceNew in newer GCP provider; was unset in old state. Do not replace existing groups.
      ResourceOptions.gcp(Names.ignoreInitialGroupConfig)
    )

  override protected def build(): Seq[Output[?]] =
    val people = User.groupPeople(owners, managers, members)
    Seq(group) ++
      IamBindings.eachStaticRole(pulumiName, organizationRoles) { (role, principalResourceName) =>
        besom.api.gcp.organizations.IamMember(
          Names.organizationIamName(principalResourceName, role),
          besom.api.gcp.organizations.IamMemberArgs(
            orgId = gcp.orgId,
            member = pulumiName,
            role = Names.iamRole(role)
          ),
          ResourceOptions.gcpDependsOn(Seq(group))
        )
      } ++
    people.map { (user, owner, manager) =>
      membership(user, membershipRoles(owner, manager))
    }

  private val groupLabels: Map[String, String] = Map("cloudidentity.googleapis.com/groups.discussion_forum" -> "")

  private def membershipRoles(owner: Boolean, manager: Boolean): List[GroupMembershipRoleArgs] =
    Names.groupMembershipRoles(owner, manager).map(groupRole)

  private def membership(
    user: User,
    roles: List[GroupMembershipRoleArgs]
  )(using ctx: Context): Output[GroupMembership] =
    // A method selection inlined into the resource name is not an interpolation Besom accepts.
    val userResourceName = user.resourceName
    GroupMembership(
      Names.groupMembershipName(email, userResourceName),
      GroupMembershipArgs(
        group = group.id,
        preferredMemberKey = GroupMembershipPreferredMemberKeyArgs(id = user.email),
        roles = roles
      ),
      ResourceOptions.gcpDependsOn(Seq(group), Names.ignoreCreateIgnoreAlreadyExists)
    )

  private def groupRole(name: String): GroupMembershipRoleArgs = GroupMembershipRoleArgs(name = name)
