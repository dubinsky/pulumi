package org.podval.tools.besom

import besom.api.gcp.serviceaccount.{Account, AccountArgs}
import besom.{Context, Output}

// pulumi import "gcp:serviceaccount/account:Account" "serviceAccount:<id>@<project id>" "projects/<project id>/serviceAccounts/<id>@<project id>.iam.gserviceaccount.com"
final class ServiceAccount(
  project: Project,
  accountId: ServiceAccountId,
  displayName: String,
  description: String,
  organizationRoles: Seq[String] = Seq.empty,
  projectRoles: Seq[String] = Seq.empty
)(using ctx: Context, gcp: Gcp) extends WithResources:
  val id: String = accountId.value

  val pulumiName: String = Names.serviceAccountPulumiName(id, project.id)
  val member: String = Names.serviceAccountMemberName(id, project.id)
  // GCP Key and key-admin IamMember take this resource name, not the Pulumi name.
  val resourceName: String = Names.serviceAccountResourceName(id, project.id)

  // Direct call. project.id is the constructor string. dependsOn keeps the account after the project.
  // Main and Bucket read this value.
  val account: Output[Account] =
    Account(Names.serviceAccountPulumiName(id, project.id), AccountArgs(
      project = project.id,
      accountId = id,
      displayName = displayName,
      description = description
    ), ResourceOptions.gcpDependsOn(Seq(project.project)))

  override protected def build(): Seq[Output[?]] =
    Seq(account) ++
      IamBindings.eachStaticRole(pulumiName, organizationRoles) { (role, principalResourceName) =>
        besom.api.gcp.organizations.IamMember(
          Names.organizationIamName(principalResourceName, role),
          besom.api.gcp.organizations.IamMemberArgs(
            orgId = gcp.orgId,
            member = member,
            role = Names.iamRole(role)
          ),
          ResourceOptions.gcpDependsOn(Seq(account))
        )
      } ++
      IamBindings.eachStaticRole(pulumiName, projectRoles) { (role, principalResourceName) =>
        besom.api.gcp.projects.IamMember(
          Names.projectIamName(project.id, principalResourceName, role),
          besom.api.gcp.projects.IamMemberArgs(
            project = project.id,
            member = member,
            role = Names.iamRole(role)
          ),
          ResourceOptions.gcpDependsOn(Seq(account, project.project))
        )
      }

