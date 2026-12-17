package org.podval.tools.besom

import besom.Pulumi.PulumiInterpolationOps
import besom.{Context, Output}
import besom.api.gcp.cloudidentity.inputs.{GroupGroupKeyArgs, GroupMembershipPreferredMemberKeyArgs, GroupMembershipRoleArgs}
import besom.api.gcp.cloudidentity.{Group as GroupGCP, GroupArgs, GroupMembership, GroupMembershipArgs}

final class Group(
  name: String,
  displayName: String,
  description: String,
  owners: Seq[User],
  members: Seq[User],
  organizationRoles: Seq[String],
  managers: Seq[User] = Seq.empty
)(using ctx: Context, gcp: Gcp) extends WithResources:
  // pulumi import "gcp:cloudidentity/group:Group" "group:<group email>" "groups/<group id #>"
  // Note: for members - "memberships", unlike Terraform ids where "members" is used!
  // pulumi import "gcp:cloudidentity/groupMembership:GroupMembership" "group:<group email>/user:<email>" "groups/<group id #>/memberships/<user id #>"
  // Direct call, so the group registers when WithResources runs, after DnsZone.zone
  // registered during dnsZones(). A class-body GroupGCP would register every group earlier.
  // Reading `group` forces the same lazy val.
  lazy val group: Output[GroupGCP] =
    val groupEmail: String = Names.mailbox(name, gcp.domain)
    GroupGCP(
      Names.groupPulumiName(groupEmail),
      GroupArgs(
        displayName = displayName,
        description = description,
        groupKey = GroupGroupKeyArgs(id = groupEmail),
        labels = groupLabels,
        parent = pulumi"customers/${gcp.directoryCustomerId}"
      ),
      // ForceNew in newer GCP provider; was unset in old state. Do not replace existing groups.
      gcpResourceOptions(Names.ignoreInitialGroupConfig)
    )

  override lazy val resources: Seq[Output[?]] =
    val people = User.groupPeople(owners, managers, members)
    Seq(group) ++ WithResources(Seq(
      OrganizationIam(group, organizationRoles)
    )) ++
    people.map { (user, owner, manager) =>
      membership(group, user, membershipRoles(owner, manager))
    }

  private val groupLabels: Map[String, String] = Map("cloudidentity.googleapis.com/groups.discussion_forum" -> "")

  private def membershipRoles(owner: Boolean, manager: Boolean): List[GroupMembershipRoleArgs] =
    List(groupRole("MEMBER")) ++
      (if owner then List(groupRole("OWNER")) else Nil) ++
      (if manager then List(groupRole("MANAGER")) else Nil)

  private def membership(
    group: Output[GroupGCP],
    user: User,
    roles: List[GroupMembershipRoleArgs]
  )(using ctx: Context): Output[GroupMembership] =
    for
      groupEmail: String <- group.groupKey.id
      result: GroupMembership <-
        // A method selection inlined into the resource name is not an interpolation Besom accepts.
        val userResourceName = user.resourceName
        GroupMembership(
          Names.groupMembershipName(groupEmail, userResourceName),
          GroupMembershipArgs(
            group = group.id,
            preferredMemberKey = GroupMembershipPreferredMemberKeyArgs(id = user.email),
            roles = roles
          ),
          gcpResourceOptions(Names.ignoreCreateIgnoreAlreadyExists)
        )
    yield result

  private def groupRole(name: String): GroupMembershipRoleArgs = GroupMembershipRoleArgs(name = name)
