package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.organizations.{Project as ProjectGCP, ProjectArgs}
import besom.api.gcp.projects.{Service, ServiceArgs}

// pulumi import "gcp:organizations/project:Project" "project:<project id>" "projects/<project id>"
final class Project(
  projectId: ProjectId,
  displayName: String,
  services: Seq[String],
  labels: Map[String, String] = Map.empty,
  // Games and Firebase pass false by name. The default stays true.
  autoCreateNetwork: Boolean = true
)(using ctx: Context, gcp: Gcp) extends WithResources:
  val id: String = projectId.value
  // Checked before ProjectGCP registers, so a repeated service fails before registering a second URN.
  Project.requireDistinctServices(id, services)
  // Exposed for dependsOn from buckets, service accounts, and ProjectIam.
  val project: Output[ProjectGCP] = ProjectGCP(name = Names.projectPulumiName(id), ProjectArgs(
    orgId = gcp.orgId,
    billingAccount = gcp.billingAccountId,
    projectId = id,
    name = displayName,
    // Empty stays None. Firebase is the stack that passes labels (firebase -> enabled).
    labels = if labels.isEmpty then None else Some(labels),
    autoCreateNetwork = autoCreateNetwork
  ), ResourceOptions.gcp())

  override protected def build(): Seq[Output[?]] = {
    // pulumi import "gcp:projects/service:Service" "project:<project id>/service:<service>" "<project id>/<service>.googleapis.com"
    val serviceResources: Seq[Output[Service]] =
      for service <- services yield
        Service(Names.projectServiceName(id, service), ServiceArgs(
          project = id,
          service = s"$service.googleapis.com"
        ), ResourceOptions.gcpDependsOn(Seq(project)))

    Seq(project) ++
    serviceResources
  }

object Project:
  // First repeated name, in list order. names.diff(distinct) is the multiset excess.
  private[besom] def requireDistinctServices(projectId: String, names: Seq[String]): Unit =
    val duplicate = names.diff(names.distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(s"duplicate service in project $projectId: ${duplicate.head}")
