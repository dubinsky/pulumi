package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.projects.{IamMember, IamMemberArgs}

// Pulumi name is project:$projectId/user:$email/role:$role.
// Roles are unprefixed. Names.iamRole prepends roles/ once.
// pulumi import "gcp:projects/iAMMember:IAMMember" "project:<project id>/user:<email>/role:<role>" "<project id> roles/<role> user:<email>"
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
    IamBindings.requireDistinctUsers(project.id, users)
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
