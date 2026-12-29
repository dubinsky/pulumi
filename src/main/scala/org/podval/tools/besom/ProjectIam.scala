package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.projects.{IamMember, IamMemberArgs}

// Pulumi name is project:$projectId/$principalResourceName/role:$role.
// For an Account, the name segment is serviceAccount:$id@$projectId and IamMemberArgs.member
// is principalMember (account.member, …iam.gserviceaccount.com). A User uses the same string for both.
// A ServiceAgent also uses one string for both, and that string keeps .iam.gserviceaccount.com.
// Roles are unprefixed. Names.iamRole prepends roles/ once.
// pulumi import "gcp:projects/iAMMember:IAMMember" "project:<project id>/user:<email>/role:<role>" "<project id> roles/<role> user:<email>"
// pulumi import "gcp:projects/iAMMember:IAMMember" "project:<project id>/serviceAccount:<id>@<project id>/role:<role>" "<project id> roles/<role> serviceAccount:<id>@<project id>.iam.gserviceaccount.com"
final class ProjectIam[A: Principal](
  project: Project,
  principal: Output[A],
  roles: Seq[String]
)(using ctx: Context) extends WithResources:
  override protected def build(): Seq[Output[?]] =
    IamBindings.eachRole(principal, roles) { (role, principalResourceName) =>
      IamMember(
        Names.projectIamName(project.id, principalResourceName, role), IamMemberArgs(
          project = project.id,
          member = principal.principalMember,
          role = Names.iamRole(role)
        ), ResourceOptions.gcpDependsOn(Seq(project.project)))
    }

object ProjectIam:
  def apply(
    project: Project,
    user: User,
    roles: Seq[String]
  )(using ctx: Context): WithResources =
    users(project, Seq(user), roles)

  def users(
    project: Project,
    users: Seq[User],
    roles: Seq[String]
  )(using ctx: Context): WithResources =
    new WithResources:
      override protected def build(): Seq[Output[?]] =
        users.flatMap { user =>
          IamBindings.eachStaticRole(user.resourceName, roles) { (role, principalResourceName) =>
            IamMember(
              Names.projectIamName(project.id, principalResourceName, role),
              IamMemberArgs(
                project = project.id,
                member = principalResourceName,
                role = Names.iamRole(role)
              ),
              ResourceOptions.gcpDependsOn(Seq(project.project))
            )
          }
        }
